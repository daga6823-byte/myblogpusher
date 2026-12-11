/**
 * 画像情報の取得を担当するサービス
 *
 * image_assetテーブルから画像一覧・ページング・
 * 保存先フォルダ情報を取得する。
 *
 * 画像情報の取得時は、必要に応じてキャッシュを利用する。
 */
package com.app.myblogpusher.service.Image;

import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;

import com.app.myblogpusher.dto.ImageAssetView;
import com.app.myblogpusher.dto.ImageCategoryDto;
import com.app.myblogpusher.entity.ImageAssetEntity;
import com.app.myblogpusher.entity.ImageFolderEntity;
import com.app.myblogpusher.repository.ImageAssetRepository;
import com.app.myblogpusher.repository.ImageFolderRepository;
import com.app.myblogpusher.service.Supabase.SupabaseStorageService;

@Service
public class ImageAssetQueryService {

	@Autowired
	private ImageAssetRepository imageAssetRepository;

	@Autowired
	private ImageFolderRepository imageFolderRepository;

	@Autowired
	private ImageFolderService imageFolderService;

	@Autowired
	private SupabaseStorageService supabaseStorageService;

	@Autowired
	private ImageAssetCache imageAssetCache;

	/**
	 * フォルダパスからIDを解決する。
	 */
	private Long findFolderIdByPath(Long userId, String folderPath) {
		String normalizedPath = folderPath.trim().replace('\\', '/');

		return imageFolderRepository
				.findByUserIdAndFolderPath(userId, normalizedPath)
				.map(folder -> folder.getFolderId())
				.orElse(null);
	}

	private Map<Long, String> loadFolderPathsById(Long userId) {
		return imageFolderRepository.findByUserIdOrderByFolderPathAsc(userId)
				.stream()
				.collect(Collectors.toMap(
						ImageFolderEntity::getFolderId,
						ImageFolderEntity::getFolderPath));
	}

	/**
	 * DBに記録された画像一覧からURLリストを組み立てる。
	 *
	 * Supabase側の一覧APIには依存せず、
	 * image_assetに登録された情報を使用する。
	 */
	public List<String> listImageUrls(Long userId, String folderName) {

		List<ImageAssetEntity> assets;

		if (folderName != null && !folderName.isBlank()) {
			Long folderId = findFolderIdByPath(userId, folderName);

			if (folderId == null) {
				return List.of();
			}

			assets = imageAssetRepository
					.findByUserIdAndFolderIdOrderByUploadDateDesc(
							userId,
							folderId);
		} else {
			assets = imageAssetRepository
					.findByUserIdOrderByUploadDateDesc(userId);
		}

		return assets.stream()
				.map(asset -> supabaseStorageService.getImageUrl(
						asset.getStoragePath()))
				.toList();
	}

	/**
	 * 画像一覧を取得する。
	 *
	 * 全カテゴリーの場合はログイン時に先読みした
	 * キャッシュを利用する。
	 */
	public List<ImageAssetView> listImages(Long userId, String folderName) {
		boolean allFolders = folderName == null || folderName.isBlank();

		List<ImageAssetView> cachedImages = allFolders
				? imageAssetCache.getImages(userId)
				: imageAssetCache.getFolderImages(userId, folderName);

		if (cachedImages != null) {
			return cachedImages;
		}

		Pageable pageable = PageRequest.of(0, allFolders ? 12 : 100);
		List<ImageAssetEntity> assets;

		if (allFolders) {
			assets = imageAssetRepository
					.findByUserIdOrderByUploadDateDesc(userId, pageable)
					.getContent();
		} else {
			Long folderId = findFolderIdByPath(userId, folderName);

			if (folderId == null) {
				return List.of();
			}

			assets = imageAssetRepository
					.findByUserIdAndFolderIdOrderByUploadDateDesc(
							userId,
							folderId,
							pageable)
					.getContent();
		}

		Map<Long, String> folderPathsById = loadFolderPathsById(userId);

		List<ImageAssetView> images = assets.stream()
				.map(asset -> toImageAssetView(asset, folderPathsById))
				.toList();

		if (allFolders) {
			imageAssetCache.putImages(userId, images);
		} else {
			imageAssetCache.putFolderImages(userId, folderName, images);
		}

		return images;
	}

	/**
	 * ファイル名で絞り込んだ画像一覧を取得する。
	 *
	 * 検索時はキャッシュを使わず、DBからユーザーの全画像を取得する。
	 */
	public List<ImageAssetView> listImages(
			Long userId,
			String folderName,
			String keyword) {

		if (keyword == null || keyword.isBlank()) {
			return listImages(userId, folderName);
		}

		boolean allFolders = folderName == null || folderName.isBlank();
		List<ImageAssetEntity> assets;

		if (allFolders) {
			assets = imageAssetRepository.findByUserIdOrderByUploadDateDesc(userId);
		} else {
			Long folderId = findFolderIdByPath(userId, folderName);

			if (folderId == null) {
				return List.of();
			}

			assets = imageAssetRepository
					.findByUserIdAndFolderIdOrderByUploadDateDesc(
							userId,
							folderId);
		}

		String searchKeyword = keyword.trim().toLowerCase();
		Map<Long, String> folderPathsById = loadFolderPathsById(userId);

		return assets.stream()
				.filter(asset -> asset.getFileName() != null
						&& asset.getFileName().toLowerCase().contains(searchKeyword))
				.map(asset -> toImageAssetView(asset, folderPathsById))
				.toList();
	}

	/**
	 * 画像IDからログインユーザー本人の画像URLを取得する。
	 *
	 * 他ユーザーが所有する画像は取得できない。
	 */
	public String getImageUrl(Long userId, Long imageId) {

		ImageAssetEntity asset = imageAssetRepository
				.findByImageIdAndUserId(imageId, userId)
				.orElseThrow(() -> new IllegalArgumentException("対象の画像が見つかりません。"));

		return supabaseStorageService.getImageUrl(asset.getStoragePath());
	}

	/**
	 * 画像情報を画面表示用DTOへ変換する。
	 */
	private ImageAssetView toImageAssetView(
			ImageAssetEntity asset,
			Map<Long, String> folderPathsById) {

		String folderPath;

		if (asset.getFolderId() == null) {
			if (asset.getFolderName() != null && !asset.getFolderName().isBlank()) {
				throw new IllegalStateException(
						"folder_idが未設定の画像があります。imageId=" + asset.getImageId());
			}
			folderPath = "";
		} else {
			folderPath = folderPathsById.get(asset.getFolderId());

			if (folderPath == null) {
				throw new IllegalStateException(
						"画像の保存先フォルダが見つかりません。imageId=" + asset.getImageId());
			}
		}

		return new ImageAssetView(
				asset.getImageId(),
				folderPath,
				asset.getFileName(),
				folderPath,
				asset.getUploadDate(),
				supabaseStorageService.getImageUrl(asset.getStoragePath()));
	}

	/**
	 * 画像一覧画面用に、ユーザーの全画像を取得する。
	 *
	 * 全件キャッシュがあれば再利用し、なければDBから取得してキャッシュする。
	 * DB検索はユーザーIDで絞り込み、他ユーザーの画像を混在させない。
	 */
	public List<ImageAssetView> listAllImages(Long userId) {
		List<ImageAssetView> cachedImages = imageAssetCache.getAllImages(userId);

		if (cachedImages != null) {
			return cachedImages;
		}

		List<ImageAssetEntity> assets = imageAssetRepository.findByUserIdOrderByUploadDateDesc(userId);

		Map<Long, String> folderPathsById = loadFolderPathsById(userId);

		List<ImageAssetView> images = assets.stream()
				.map(asset -> toImageAssetView(asset, folderPathsById))
				.toList();

		imageAssetCache.putAllImages(userId, images);

		return images;
	}

	/**
	 * 画像一覧をページングして取得する。
	 */
	public Page<ImageAssetView> findImagePage(
			Long userId,
			String folderName,
			Pageable pageable) {

		boolean allFolders = folderName == null || folderName.isBlank();
		Page<ImageAssetEntity> page;

		if (allFolders) {
			page = imageAssetRepository
					.findByUserIdOrderByUploadDateDesc(userId, pageable);
		} else {
			Long folderId = findFolderIdByPath(userId, folderName);

			if (folderId == null) {
				return Page.empty(pageable);
			}

			page = imageAssetRepository
					.findByUserIdAndFolderIdOrderByUploadDateDesc(
							userId,
							folderId,
							pageable);
		}

		Map<Long, String> folderPathsById = loadFolderPathsById(userId);

		return page.map(asset -> toImageAssetView(asset, folderPathsById));
	}

	/**
	* 画像保存先フォルダ一覧を取得する。
	*
	* image_folderに登録されているフォルダを返す。
	*/
	public List<ImageCategoryDto> findImageCategories(Long userId) {

		List<ImageCategoryDto> cachedCategories = imageAssetCache.getCategories(userId);

		if (cachedCategories != null) {
			return cachedCategories;
		}

		cacheImageCategoriesAndFolders(userId);

		return imageAssetCache.getCategories(userId);
	}

	/**
	 * 画像保存先フォルダ名一覧を取得する。
	 */
	public List<String> findImageFolders(Long userId) {

		List<String> cachedFolders = imageAssetCache.getFolders(userId);

		if (cachedFolders != null) {
			return cachedFolders;
		}

		cacheImageCategoriesAndFolders(userId);

		return imageAssetCache.getFolders(userId);
	}

	/**
	* image_folderから取得したパスをカテゴリーとフォルダーの
	* キャッシュへ保存する。
	*/
	private void cacheImageCategoriesAndFolders(Long userId) {

		List<String> folders = imageFolderService.findFolderPaths(userId);

		List<ImageCategoryDto> categories = folders.stream()
				.map(ImageCategoryDto::new)
				.toList();

		imageAssetCache.putCategories(userId, categories);
		imageAssetCache.putFolders(userId, folders);
	}
}