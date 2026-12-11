/**
 * 登録済み画像の確認画面、およびSupabase実ファイルからのインポート実行を担当するコントローラー
 */

package com.app.myblogpusher.controller.Image;

import java.util.HashMap;
import java.util.List;
import java.util.Map;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseBody;

import com.app.myblogpusher.dto.ImageAssetView;
import com.app.myblogpusher.entity.UserMaster;
import com.app.myblogpusher.service.ApplicationErrorLogService;
import com.app.myblogpusher.service.Facade.ImageAssetFacadeService;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpSession;

@Controller
public class ImageManageController {

	@Autowired
	private ImageAssetFacadeService imageAssetFacadeService;

	@Autowired
	private ApplicationErrorLogService applicationErrorLogService;

	/**
	 * 登録済み画像一覧表示
	 *
	 * categoryId指定時はカテゴリー内画像のみ表示。
	 * 未指定の場合は全画像表示。
	 */
	@GetMapping("/image/list")
	public String list(
			@RequestParam(required = false) String folderName,
			@RequestParam(defaultValue = "0") int page,
			@RequestParam(defaultValue = "20") int size,
			HttpSession session,
			Model model) {

		UserMaster loginUser = (UserMaster) session.getAttribute("loginUser");
		Long userId = loginUser.getUserId();

		Pageable pageable = PageRequest.of(page, size);

		Page<ImageAssetView> imagePage = imageAssetFacadeService.findImagePage(userId, folderName, pageable);

		model.addAttribute("images", imagePage.getContent());

		model.addAttribute(
				"imageCategories",
				imageAssetFacadeService.findImageCategories(userId));

		model.addAttribute("selectedFolderName", folderName);

		model.addAttribute("currentPage", page);
		model.addAttribute("totalPages", imagePage.getTotalPages());
		model.addAttribute("pageSize", size);

		return "image_list";
	}

	@PostMapping("/image/import")
	@ResponseBody
	public Map<String, Object> importImages(HttpSession session) {
		UserMaster loginUser = (UserMaster) session.getAttribute("loginUser");
		int count = imageAssetFacadeService.importExistingImages(loginUser.getUserId());
		return Map.of("result", "ok", "importedCount", count);
	}

	/**
	 * 画像新規登録画面表示
	 */
	@GetMapping("/image/new")
	public String newImage(
			HttpSession session,
			Model model) {

		UserMaster loginUser = (UserMaster) session.getAttribute("loginUser");

		model.addAttribute(
				"imageCategories",
				imageAssetFacadeService.findImageCategories(
						loginUser.getUserId()));

		return "image_new";
	}

	@PostMapping("/image/update")
	@ResponseBody
	public Map<String, Object> updateImage(
			@RequestParam Long imageId,
			@RequestParam String folderName,
			@RequestParam String fileName,
			@RequestParam(required = false) org.springframework.web.multipart.MultipartFile file,
			HttpServletRequest request,
			HttpSession session) {

		UserMaster loginUser = (UserMaster) session.getAttribute("loginUser");

		try {

			imageAssetFacadeService.updateImage(
					imageId,
					folderName,
					fileName,
					file,
					loginUser.getUserId());

			return Map.of("result", "ok");

		} catch (Exception e) {

			applicationErrorLogService.record(e, request);

			return Map.of(
					"result", "error",
					"message", "画像の更新に失敗しました");
		}
	}

	/**
	 * 画像フォルダー一覧を取得する
	 *
	 * 画像選択モーダルのカテゴリー一覧再読込で使用する。
	 */
	@GetMapping("/image/categories")
	@ResponseBody
	public Object imageCategories(HttpSession session) {

		UserMaster loginUser = (UserMaster) session.getAttribute("loginUser");

		return imageAssetFacadeService.findImageCategories(
				loginUser.getUserId());
	}

	/**
	* 保存先フォルダ一覧を取得する。
	*
	* 空フォルダを含む、ユーザーのフォルダパス一覧を返す。
	*/
	@GetMapping("/image/folders")
	@ResponseBody
	public List<String> folders(HttpSession session) {

		UserMaster loginUser = (UserMaster) session.getAttribute("loginUser");

		return imageAssetFacadeService.findImageFolders(
				loginUser.getUserId());
	}

	/**
	 * 空フォルダを含むフォルダパスを作成する。
	 */
	@PostMapping("/image/folder/create")
	@ResponseBody
	public Map<String, Object> createFolder(
			@RequestParam String folderPath,
			HttpSession session) {

		UserMaster loginUser = (UserMaster) session.getAttribute("loginUser");

		try {
			imageAssetFacadeService.createFolder(
					loginUser.getUserId(),
					folderPath);

			return Map.of("result", "ok");

		} catch (IllegalArgumentException e) {
			return Map.of(
					"result", "error",
					"message", e.getMessage());
		}
	}

	/**
	 * 画像ID一覧から画像URL一覧を取得する。
	 *
	 * ログインユーザー本人が所有する画像のみ取得する。
	 * テンプレート設定の復元で使用する。
	 */
	@PostMapping("/image/urls")
	@ResponseBody
	public Map<Long, String> getImageUrls(
			@RequestBody List<Long> imageIds,
			HttpSession session) {

		UserMaster loginUser = (UserMaster) session.getAttribute("loginUser");
		Long userId = loginUser.getUserId();

		Map<Long, String> imageUrls = new HashMap<>();

		for (Long imageId : imageIds) {
			if (imageId == null) {
				continue;
			}

			imageUrls.put(
					imageId,
					imageAssetFacadeService.getImageUrl(userId, imageId));
		}

		return imageUrls;
	}

	@PostMapping("/image/folder/rename")
	@ResponseBody
	public Map<String, Object> renameFolder(
			@RequestParam String oldFolderName,
			@RequestParam String newFolderName,
			HttpSession session) {

		UserMaster loginUser = (UserMaster) session.getAttribute("loginUser");

		try {
			imageAssetFacadeService.renameFolder(
					oldFolderName,
					newFolderName,
					loginUser.getUserId());

			return Map.of("result", "ok");

		} catch (Exception e) {
			e.printStackTrace();

			return Map.of(
					"result", "error",
					"message", e.getMessage() != null
							? e.getMessage()
							: "フォルダ名の変更に失敗しました");
		}
	}
}