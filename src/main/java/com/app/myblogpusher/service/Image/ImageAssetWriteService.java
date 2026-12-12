/**
 * 画像情報の登録・更新・削除を担当するサービス
 *
 * Supabase Storage上の実ファイル操作と、
 * image_assetテーブルへの登録・更新・削除をまとめて行う。
 * Storage操作はSupabaseFacadeを経由して行う。
 *
 * 画像情報の参照処理はImageAssetQueryServiceが担当する。
 */
package com.app.myblogpusher.service.Image;

import java.io.File;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.StandardCopyOption;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.web.multipart.MultipartFile;

import com.app.myblogpusher.entity.ImageAssetEntity;
import com.app.myblogpusher.repository.ImageAssetRepository;
import com.app.myblogpusher.service.Facade.SupabaseFacadeService;

import jakarta.transaction.Transactional;

@Service
public class ImageAssetWriteService {

	@Autowired
	private ImageAssetRepository imageAssetRepository;

	@Autowired
	private SupabaseFacadeService supabaseFacade;

	@Autowired
	private ImageConvertService imageConvertService;

	@Autowired
	private ImageAssetCache imageAssetCache;

	@Autowired
	private ImageFolderService imageFolderService;

	/**
	* 画像をアップロードし、image_assetに記録する。
	*
	* folderNameが未指定の場合はmiscフォルダを使用する。
	*/
	public ImageAssetEntity uploadAndRegister(
			MultipartFile file,
			String folderName,
			String outputFormat,
			Long userId) throws IOException {

		String resolvedFolderName = folderName != null && !folderName.isBlank()
				? normalizeFolderPath(folderName)
				: "misc";

		Long folderId = imageFolderService.ensureFolderPath(
				userId,
				resolvedFolderName);

		String originalName = file.getOriginalFilename();

		if (originalName == null || originalName.isBlank()) {
			throw new IOException("ファイル名が取得できません");
		}

		String originalBaseName = originalName.replace('\\', '/');
		originalBaseName = originalBaseName.substring(
				originalBaseName.lastIndexOf('/') + 1);

		File convertedFile = null;
		File uploadDirectory = null;
		File uploadFile = null;
		String fileName;
		String storagePath;

		try {
			convertedFile = imageConvertService.convert(file, outputFormat);

			String convertedName = convertedFile.getName();
			int originalExtensionIndex = originalBaseName.lastIndexOf('.');
			int convertedExtensionIndex = convertedName.lastIndexOf('.');

			if (originalExtensionIndex <= 0 || convertedExtensionIndex < 0) {
				throw new IOException("画像ファイルの拡張子を取得できません");
			}

			fileName = validateStorageFileName(
					originalBaseName.substring(0, originalExtensionIndex)
							+ convertedName.substring(convertedExtensionIndex));

			uploadDirectory = Files.createTempDirectory("myblogpusher-upload-").toFile();
			uploadFile = new File(uploadDirectory, fileName);

			Files.copy(
					convertedFile.toPath(),
					uploadFile.toPath(),
					StandardCopyOption.REPLACE_EXISTING);

			storagePath = supabaseFacade.uploadImage(
					uploadFile,
					resolvedFolderName);

		} finally {
			deleteTemporaryFile(uploadFile, convertedFile, uploadDirectory);
		}

		ImageAssetEntity asset = new ImageAssetEntity();
		asset.setUserId(userId);
		asset.setFolderId(folderId);
		asset.setFolderName(resolvedFolderName);
		asset.setFileName(fileName);
		asset.setStoragePath(storagePath);
		asset.setUploadDate(LocalDateTime.now());
		asset.setCreateUser(userId);
		asset.setUpdateUser(userId);
		asset.setCreateDate(LocalDateTime.now());

		imageAssetRepository.save(asset);
		imageAssetCache.clear(userId);

		return asset;
	}

	/**
	 * 登録済み画像情報を更新する。
	 *
	 * 保存先フォルダ、画像名、画像ファイルの変更に対応する。
	 */
	public void updateImage(
			Long imageId,
			String folderName,
			String fileName,
			MultipartFile file,
			Long userId) throws IOException {

		ImageAssetEntity asset = imageAssetRepository.findById(imageId)
				.orElseThrow();

		if (!asset.getUserId().equals(userId)) {
			throw new IllegalStateException(
					"他ユーザーの画像は更新できません");
		}

		String currentFileName = asset.getFileName();
		String newFolderName = normalizeFolderPath(folderName);
		Long newFolderId = imageFolderService.ensureFolderPath(
				userId,
				newFolderName);

		boolean folderChanged = asset.getFolderId() == null
				? !newFolderName.equals(asset.getFolderName())
				: !asset.getFolderId().equals(newFolderId);

		String newFileName = validateStorageFileName(fileName);

		if (file != null && !file.isEmpty()) {
			File convertedFile = imageConvertService.convert(file);
			File uploadDirectory = null;
			File uploadFile = null;

			try {
				String originalName = file.getOriginalFilename();

				if (originalName == null) {
					throw new IOException("ファイル名が取得できません");
				}

				if (originalName.toLowerCase().endsWith(".heic")) {
					int extensionIndex = newFileName.lastIndexOf('.');

					if (extensionIndex <= 0) {
						throw new IllegalArgumentException(
								"画像名に拡張子を指定してください");
					}

					newFileName = newFileName.substring(0, extensionIndex) + ".webp";
				}

				uploadDirectory = Files.createTempDirectory("myblogpusher-upload-").toFile();
				uploadFile = new File(uploadDirectory, newFileName);

				Files.copy(
						convertedFile.toPath(),
						uploadFile.toPath(),
						StandardCopyOption.REPLACE_EXISTING);

				if (folderChanged || !currentFileName.equals(newFileName)) {
					String newStoragePath = supabaseFacade.renameImage(
							asset.getStoragePath(),
							newFolderName,
							newFileName,
							uploadFile);

					asset.setFolderName(newFolderName);
					asset.setFileName(newFileName);
					asset.setStoragePath(newStoragePath);
				} else {
					supabaseFacade.replaceImage(
							asset.getStoragePath(),
							uploadFile);
				}

			} finally {
				deleteTemporaryFile(uploadFile, convertedFile, uploadDirectory);
			}

		} else if (folderChanged || !currentFileName.equals(newFileName)) {
			String newStoragePath = supabaseFacade.renameImage(
					asset.getStoragePath(),
					newFolderName,
					newFileName,
					null);

			asset.setFolderName(newFolderName);
			asset.setFileName(newFileName);
			asset.setStoragePath(newStoragePath);
		}

		asset.setFolderId(newFolderId);
		asset.setUpdateUser(userId);

		imageAssetRepository.save(asset);
		imageAssetCache.clear(userId);
	}

	private String validateStorageFileName(String fileName) {
		if (fileName == null
				|| fileName.isBlank()
				|| fileName.length() > 255
				|| ".".equals(fileName)
				|| "..".equals(fileName)
				|| fileName.contains("/")
				|| fileName.contains("\\")
				|| fileName.contains(":")
				|| fileName.chars().anyMatch(Character::isISOControl)) {
			throw new IllegalArgumentException("画像名が不正です");
		}

		return fileName;
	}

	/**
	 * 画像を削除する。
	 *
	 * image_assetの登録情報と、
	 * Supabase Storage上の実ファイルを削除する。
	 */
	public void deleteImage(
			Long imageId,
			Long userId) {

		ImageAssetEntity asset = imageAssetRepository.findById(imageId)
				.orElseThrow();

		// 他ユーザーの画像削除防止
		if (!asset.getUserId().equals(userId)) {
			throw new IllegalStateException(
					"他ユーザーの画像は削除できません");
		}

		// Storage上の実ファイル削除
		supabaseFacade.deleteImage(
				asset.getStoragePath());

		// DB削除
		imageAssetRepository.delete(asset);

		// 画像削除により一覧・カテゴリー・フォルダ情報が変わるため、
		// 次回表示時に最新情報を取得する。
		imageAssetCache.clear(userId);
	}

	/**
	 * フォルダ名を変更し、Storage上の実ファイルとDB登録情報を更新する。
	 */
	@Transactional
	public void renameFolder(
			String oldFolderName,
			String newFolderName,
			Long userId) {

		String oldFolderPath = normalizeFolderPath(oldFolderName);
		String newFolderPath = normalizeFolderPath(newFolderName);

		if (oldFolderPath.equals(newFolderPath)) {
			throw new IllegalArgumentException(
					"変更前後のフォルダパスが同じです");
		}

		if (newFolderPath.startsWith(oldFolderPath + "/")) {
			throw new IllegalArgumentException(
					"移動先を移動元フォルダの配下には指定できません");
		}

		List<Long> folderIds = imageFolderService.findFolderIdsByPathTree(userId, oldFolderPath);

		List<ImageAssetEntity> assets = folderIds.isEmpty()
				? List.of()
				: imageAssetRepository
						.findByUserIdAndFolderIdInOrderByUploadDateDesc(
								userId,
								folderIds);

		if (assets.isEmpty()) {
			throw new IllegalArgumentException(
					"変更対象の画像が見つかりません");
		}

		Map<String, String> movedPaths = supabaseFacade.renameFolder(
				oldFolderPath,
				newFolderPath);

		try {
			for (ImageAssetEntity asset : assets) {
				String newStoragePath = movedPaths.get(asset.getStoragePath());

				if (newStoragePath == null) {
					throw new IllegalStateException(
							"Storage上の画像パスとDB登録情報が一致しません");
				}

				String currentFolderPath = asset.getFolderName();
				if (currentFolderPath == null
						|| (!currentFolderPath.equals(oldFolderPath)
								&& !currentFolderPath.startsWith(oldFolderPath + "/"))) {
					throw new IllegalStateException(
							"画像のfolder_idとfolder_nameが一致しません。imageId="
									+ asset.getImageId());
				}

				String relativeFolderPath = currentFolderPath.substring(oldFolderPath.length());

				asset.setFolderName(newFolderPath + relativeFolderPath);
				asset.setStoragePath(newStoragePath);
				asset.setUpdateUser(userId);
			}

			imageFolderService.moveFolderPath(
					userId,
					oldFolderPath,
					newFolderPath);

			imageAssetRepository.saveAll(assets);
			imageAssetRepository.flush();
			imageAssetCache.clear(userId);

		} catch (Exception e) {
			try {
				supabaseFacade.restoreMovedPaths(movedPaths);
			} catch (Exception rollbackException) {
				e.addSuppressed(rollbackException);
			}

			throw new RuntimeException(
					"フォルダ情報の更新に失敗しました", e);
		}
	}

	private String normalizeFolderPath(String folderPath) {
		if (folderPath == null || folderPath.isBlank()) {
			throw new IllegalArgumentException("フォルダパスを指定してください");
		}

		String normalizedPath = folderPath.trim().replace('\\', '/');

		if (normalizedPath.length() > 255
				|| normalizedPath.startsWith("/")
				|| normalizedPath.endsWith("/")) {
			throw new IllegalArgumentException("フォルダパスが不正です");
		}

		List<String> segments = List.of(normalizedPath.split("/", -1));

		if (segments.stream().anyMatch(segment -> segment.isBlank()
				|| ".".equals(segment)
				|| "..".equals(segment))) {
			throw new IllegalArgumentException("フォルダパスが不正です");
		}

		return String.join("/", segments);
	}

	/**
	 * 一時ファイルを削除する。
	 *
	 * 削除に失敗した場合は、原因をログに記録する。
	 */
	private void deleteTemporaryFile(File... files) {
		for (File file : files) {
			if (file == null) {
				continue;
			}

			try {
				Files.deleteIfExists(file.toPath());
			} catch (IOException e) {
				System.err.println(
						"一時ファイルの削除に失敗しました: "
								+ file.getAbsolutePath()
								+ " / "
								+ e.getMessage());
			}
		}
	}
}