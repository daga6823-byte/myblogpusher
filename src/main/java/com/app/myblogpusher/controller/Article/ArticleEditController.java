/**
 * 記事編集機能を担当するコントローラー
 * 編集画面表示、下書き保存、添削処理を管理
 */

package com.app.myblogpusher.controller.Article;

import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.util.List;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.ResponseEntity;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseBody;

import com.app.myblogpusher.dto.Category.CategorySelectView;
import com.app.myblogpusher.entity.UserMaster;
import com.app.myblogpusher.entity.UserRepositoryEntity;
import com.app.myblogpusher.entity.Article.ArticleEntity;
import com.app.myblogpusher.entity.Article.ArticleWorkEntity;
import com.app.myblogpusher.repository.UserRepositoryRepository;
import com.app.myblogpusher.repository.Article.ArticleRepository;
import com.app.myblogpusher.service.Article.ArticleWorkService;
import com.app.myblogpusher.service.Article.ArticleWorkspaceService;
import com.app.myblogpusher.service.Category.CategoryPathService;
import com.app.myblogpusher.service.Category.CategorySelectionService;
import com.app.myblogpusher.service.Facade.ImageAssetFacadeService;
import com.app.myblogpusher.util.ArticleSaveUtil;

import jakarta.servlet.http.HttpSession;

@Controller
public class ArticleEditController {

	@Autowired
	private ArticleWorkService articleWorkService;

	@Autowired
	private ArticleWorkspaceService workspaceService;

	@Autowired
	private ArticleSaveUtil articleSaveUtil;

	@Autowired
	private ImageAssetFacadeService imageAssetFacadeService;

	@Autowired
	private ArticleRepository articleRepository;

	@Autowired
	private UserRepositoryRepository userRepositoryRepository;

	@Autowired
	private CategorySelectionService categorySelectionService;

	@Autowired
	private CategoryPathService categoryPathService;

	/**
	 * 記事編集画面で選択されたカテゴリー経路からgroupIdを取得する。
	 *
	 * カテゴリー経路に対応するCategoryRelationが存在する場合のみ返す。
	 */
	@GetMapping("/article/category/group-id")
	@ResponseBody
	public ResponseEntity<Long> resolveCategoryGroupId(
			@RequestParam String categoryPath,
			HttpSession session) {

		UserMaster loginUser = (UserMaster) session.getAttribute("loginUser");

		Long userId = loginUser.getUserId();

		Long groupId = categoryPathService.findGroupIdByFullPath(
				userId,
				categoryPath);

		if (groupId == null) {
			return ResponseEntity.notFound().build();
		}

		return ResponseEntity.ok(groupId);
	}

	/**
	 * 記事編集画面を表示
	 * 下書きがあれば表示、無ければworkspaceから復元
	 */
	@GetMapping("/article/edit")
	public String editForm(@RequestParam(required = false) Long workId,
			@RequestParam(required = false) Boolean saved,
			@RequestParam(required = false) String categoryPath,
			@RequestParam(required = false) String newCategoryName,
			@RequestParam(required = false) String newCategoryDisplayName,
			HttpSession session,
			Model model) {

		UserMaster loginUser = (UserMaster) session.getAttribute("loginUser");
		Long userId = loginUser.getUserId();

		UserRepositoryEntity repo = userRepositoryRepository.findByUserId(userId)
				.orElse(null);

		List<CategorySelectView> categories = categorySelectionService.findCategorySelects(userId);
		model.addAttribute("categories", categories);
		model.addAttribute("newCategoryName", newCategoryName);
		model.addAttribute("newCategoryDisplayName", newCategoryDisplayName);

		// 画面表示ではサーバー側のカテゴリー登録完了を待たない。
		model.addAttribute("resolvedCategoryGroupId", null);

		// 画像モーダル用
		// 登録済み画像の保存先フォルダ一覧を取得
		model.addAttribute(
				"imageFolders",
				imageAssetFacadeService.findImageCategories(userId));

		ArticleWorkEntity work = null;

		if (workId != null) {

			// 既存の下書きを編集中の場合は、ログインユーザー本人の下書きの内容を優先する。

			work = articleWorkService.findById(workId, userId);

			// エラー記事を修正画面で開いたら下書き状態に戻す。
			if (work.getStatus() == 2) {
			    articleWorkService.updateStatus(workId, 0, userId);
			    work.setStatus(0);
			}

			model.addAttribute("work", work);

			// 旧categoryGroupIdではなく、ArticleWorkに保存されたhugoPathを使用する。

			model.addAttribute("categoryGroupId", work.getCategoryGroupId());

			// URLにカテゴリー経路がない場合は、ArticleWorkのhugoPathを使用する。

			if (categoryPath == null || categoryPath.isBlank()) {

				categoryPath = work.getHugoPath();

			}

		} else {

			// 新規編集画面では、保存済みワークスペースから入力内容を復元する。
			var workspaceOptional = workspaceService.find(userId);

			if (workspaceOptional.isPresent()) {

				var workspace = workspaceOptional.get();

				model.addAttribute("workspace", workspace);

				model.addAttribute("categoryGroupId", workspace.getCategoryGroupId());

				// URLにカテゴリー経路がない場合は、保存済みのPathを使用する。
				if (categoryPath == null || categoryPath.isBlank()) {

					categoryPath = categoryPathService.findCategoryPathByGroupId(
							workspace.getCategoryGroupId());

				}

			}

		}

		// 編集画面のカテゴリー選択復元用Path
		model.addAttribute("categoryPath", categoryPath);

		if (work != null) {

			ArticleEntity article = null;

			if (work.getArticleId() != null) {
			    article = articleRepository.findById(work.getArticleId())
			            .orElse(null);
			}

			model.addAttribute(
			        "articleId",
			        article != null ? article.getArticleId() : null);

			if (article != null) {

				model.addAttribute(
						"createDate",
						article.getCreateDate() != null
								? article.getCreateDate().toString()
								: null);

				model.addAttribute(
						"updateDate",
						article.getUpdateDate() != null
								? article.getUpdateDate().toString()
								: null);

			} else {

				model.addAttribute(
						"createDate",
						work.getCreateDate() != null
								? work.getCreateDate().toString()
								: null);

				model.addAttribute(
						"updateDate",
						work.getUpdateDate() != null
								? work.getUpdateDate().toString()
								: null);
			}
		}

		model.addAttribute(
				"siteUrl",
				repo != null
						? "https://" + repo.getRepoName().toLowerCase()
						: "");

		model.addAttribute("saved", saved != null && saved);

		return "article/article_edit";
	}

	/**
	 * 下書きを保存
	 */
	@PostMapping("/article/save")
	public String saveDraft(@RequestParam(required = false) Long workId,
			@RequestParam String categorySelect,
			@RequestParam(required = false) String newCategoryName,
			@RequestParam(required = false) String newCategoryDisplayName,
			@RequestParam String title,
			@RequestParam String content,
			@RequestParam(required = false) String redirectTo,
			HttpSession session) {

		UserMaster loginUser = (UserMaster) session.getAttribute("loginUser");
		Long userId = loginUser.getUserId();

		Long savedWorkId = articleSaveUtil.doSaveDraft(
		        workId,
		        categorySelect,
		        newCategoryName,
		        newCategoryDisplayName,
		        title,
		        content,
		        userId);

		if (savedWorkId == null) {
			return "redirect:/article/edit";
		}

		if ("home".equals(redirectTo)) {
			return "redirect:/home";
		}

		if ("list".equals(redirectTo)) {
			return "redirect:/article/list";
		}

		// 下書き保存後は一時ワークスペースを削除
		workspaceService.delete(userId);

		// 保存後のArticleWorkに記録されたカテゴリー経路を使用する。
		String savedCategoryPath = articleWorkService
				.findById(savedWorkId, userId)
				.getHugoPath();

		return "redirect:/article/edit?workId=" + savedWorkId
				+ "&saved=true"
				+ "&categoryPath="
				+ URLEncoder.encode(
						savedCategoryPath == null ? "" : savedCategoryPath,
						StandardCharsets.UTF_8)
				+ "&newCategoryName="
				+ URLEncoder.encode(
						newCategoryName == null ? "" : newCategoryName,
						StandardCharsets.UTF_8)
				+ "&newCategoryDisplayName="
				+ URLEncoder.encode(
						newCategoryDisplayName == null ? "" : newCategoryDisplayName,
						StandardCharsets.UTF_8);
	}
}
