/**
 * 画像機能を担当するコントローラー
 *
 * DB(image_asset)に記録された画像の一覧取得、
 * Supabase Storageへのアップロード、
 * 画像削除、
 * カテゴリーに基づくデフォルトフォルダ名の取得を行う。
 */

package com.app.myblogpusher.controller.Image;

import java.io.IOException;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Controller;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseBody;
import org.springframework.web.client.HttpClientErrorException;
import org.springframework.web.multipart.MultipartFile;

import com.app.myblogpusher.dto.ImageAssetView;
import com.app.myblogpusher.entity.ImageAssetEntity;
import com.app.myblogpusher.entity.UserMaster;
import com.app.myblogpusher.service.Facade.ImageAssetFacadeService;
import com.app.myblogpusher.service.Image.ImageUploadRateLimitService;

import jakarta.servlet.http.HttpSession;

@Controller
public class ImageAssetController {

	@Autowired
	private ImageAssetFacadeService imageAssetFacadeService;

	@Autowired
	private ImageUploadRateLimitService imageUploadRateLimitService;

	private static final Logger logger = LoggerFactory.getLogger(ImageAssetController.class);

	/**
	 * DBに記録された画像一覧をJSONで返す
	 *
	 * URLだけでは削除対象を特定できないため、
	 * imageIdを含めたImageAsset情報を返す。
	 */
	@GetMapping("/article/images")
	@ResponseBody
	public List<ImageAssetView> getImages(
			@RequestParam(required = false) String folderName,
			@RequestParam(required = false) String keyword,
			HttpSession session) {

		UserMaster loginUser = (UserMaster) session.getAttribute("loginUser");

		return imageAssetFacadeService.listImages(
				loginUser.getUserId(),
				folderName,
				keyword);
	}

	/**
	 * 画像一覧画面用に、ログインユーザーの全画像を取得する。
	 */
	@GetMapping("/article/images/all")
	@ResponseBody
	public List<ImageAssetView> getAllImages(HttpSession session) {
		UserMaster loginUser = (UserMaster) session.getAttribute("loginUser");
		return imageAssetFacadeService.listAllImages(loginUser.getUserId());
	}

	/**
	 * カテゴリーIDからデフォルトのフォルダ名（スラッグ）を返す
	 */
	/**
	 * 画像をアップロードし、
	 * Supabase StorageとDB(image_asset)へ登録する
	 */

	@PostMapping("/article/images/upload")
	@ResponseBody
	public Map<String, Object> upload(
			@RequestParam("files") List<MultipartFile> files,
			@RequestParam(required = false) String folderName,
			@RequestParam(defaultValue = "original") String outputFormat,
			HttpSession session) {

		UserMaster loginUser = (UserMaster) session.getAttribute("loginUser");
		Long userId = loginUser.getUserId();

		if (!imageUploadRateLimitService.isAllowed(userId)) {
			return Map.of(
					"result", "error",
					"message", "アップロード回数の上限に達しました。しばらく待ってから再試行してください");
		}

		List<Map<String, String>> results = new ArrayList<>();

		for (MultipartFile file : files) {
			if (file == null || file.isEmpty()) {
				results.add(Map.of(
						"result", "error",
						"fileName", file == null ? "" : file.getOriginalFilename(),
						"message", "空のファイルです"));
				continue;
			}

			if (file.getSize() > 5L * 1024 * 1024) {
				results.add(Map.of(
						"result", "error",
						"fileName", file.getOriginalFilename(),
						"message", "ファイルサイズは5MB以下にしてください"));
				continue;
			}

			try {
				ImageAssetEntity asset = imageAssetFacadeService.uploadAndRegister(
						file, folderName, outputFormat, userId);

				results.add(Map.of(
						"result", "ok",
						"folderName", asset.getFolderName(),
						"fileName", asset.getFileName()));

			} catch (HttpClientErrorException e) {

				String responseBody = e.getResponseBodyAsString();

				logger.warn(
						"画像アップロードに失敗しました。fileName={}, status={}, response={}",
						file.getOriginalFilename(),
						e.getStatusCode(),
						responseBody);

				String message = responseBody.toLowerCase().contains("duplicate")
						? "同じフォルダに同名の画像が既に存在します"
						: "画像のアップロードに失敗しました";

				results.add(Map.of(
						"result", "error",
						"fileName", file.getOriginalFilename(),
						"message", message));

			            } catch (IllegalArgumentException e) {
                logger.warn(
                        "画像アップロードの入力が不正です。fileName={}, message={}",
                        file.getOriginalFilename(),
                        e.getMessage());

                results.add(Map.of(
                        "result", "error",
                        "fileName", file.getOriginalFilename(),
                        "message", e.getMessage()));

            } catch (IOException e) {
                logger.error(
                        "画像アップロードに失敗しました。fileName={}",
                        file.getOriginalFilename(),
                        e);

                results.add(Map.of(
                        "result", "error",
                        "fileName", file.getOriginalFilename(),
                        "message", "アップロードに失敗しました"));
            }
		}

		long successCount = results.stream()
				.filter(result -> "ok".equals(result.get("result")))
				.count();

		return Map.of(
				"result", successCount == files.size() ? "ok" : "partial",
				"successCount", successCount,
				"totalCount", files.size(),
				"results", results);
	}

	/**
	 * 画像削除
	 *
	 * image_asset情報を削除し、
	 * Supabase Storage上のファイルも削除する。
	 */
	@PostMapping("/article/images/delete")
	@ResponseBody
	public Map<String, Object> delete(
			@RequestParam Long imageId,
			HttpSession session) {

		UserMaster loginUser = (UserMaster) session.getAttribute("loginUser");

		try {

			imageAssetFacadeService.deleteImage(
					imageId,
					loginUser.getUserId());

			return Map.of(
					"result",
					"ok");

		} catch (Exception e) {

			return Map.of(
					"result",
					"error",
					"message",
					"削除に失敗しました");
		}
	}
}