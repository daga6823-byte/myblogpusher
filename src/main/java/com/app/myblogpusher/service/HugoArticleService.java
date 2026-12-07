/**
 * Hugoの記事ファイル生成を担当するサービス
 *
 * カテゴリー階層からパスを生成し、
 * _index.md と記事Markdownを作成する。
 */

package com.app.myblogpusher.service;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.List;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import org.eclipse.jgit.api.Git;
import org.eclipse.jgit.api.errors.GitAPIException;
import org.springframework.stereotype.Service;

import com.app.myblogpusher.entity.Article.ArticleCategory;
import com.app.myblogpusher.entity.Article.ArticleEntity;
import com.app.myblogpusher.entity.Article.ArticleTemplateCellEntity;
import com.app.myblogpusher.repository.CategoryRelationRepository;
import com.app.myblogpusher.repository.Article.ArticleCategoryRepository;
import com.app.myblogpusher.service.Article.ArticleTemplateCellService;
import com.app.myblogpusher.service.Image.ImageAssetQueryService;
import com.app.myblogpusher.service.Template.TemplateRenderService;

import lombok.RequiredArgsConstructor;

@Service
@RequiredArgsConstructor
public class HugoArticleService {

	private final ArticleCategoryRepository articleCategoryRepository;

	private final CategoryRelationRepository categoryRelationRepository;

	private final TemplateRenderService templateRenderService;

	private final ImageAssetQueryService imageAssetQueryService;

	private final ArticleTemplateCellService articleTemplateCellService;

	public void createArticle(
			Git git,
			String repoPath,
			ArticleEntity article,
			String slug)
			throws IOException, GitAPIException {

		String categoryPath = article.getHugoPath();

		createCategoryIndexesRecursively(
				git,
				repoPath,
				categoryPath,
				article.getUserId());

		String hugoPath = article.getHugoPath() + "/" + slug;

		Path contentPath = Paths.get(
				repoPath,
				"content",
				hugoPath + ".md");

		contentPath.getParent().toFile().mkdirs();

		String content = article.getContent();
		Map<String, String> rendered = null;

		Long templateId = article.getTemplateId();

		if (templateId != null) {

			String backgroundImageUrl = null;

			if (article.getTemplateBackgroundImageAssetId() != null) {
				backgroundImageUrl = imageAssetQueryService.getImageUrl(
						article.getUserId(),
						article.getTemplateBackgroundImageAssetId());
			}

			List<ArticleTemplateCellEntity> cells = articleTemplateCellService.findByArticleId(
					article.getUserId(),
					article.getArticleId());

			rendered = templateRenderService.generate(
					article.getUserId(),
					templateId,
					backgroundImageUrl,
					cells);

			String templateHtml = rendered.get("html");

			if (templateHtml == null || templateHtml.isBlank()) {
				throw new IllegalStateException(
						"テンプレートHTMLを生成できませんでした。templateId=" + templateId);
			}

			content = replaceTemplateHtml(content, templateHtml);
		}

		Files.write(
				contentPath,
				content.getBytes(StandardCharsets.UTF_8));

		git.add().addFilepattern("content").call();

		if (rendered != null) {
			saveTemplateCss(git, repoPath, rendered);
		}
	}

	private void createCategoryIndexesRecursively(
			Git git,
			String repoPath,
			String categoryPath,
			Long userId)
			throws IOException, GitAPIException {

		Path currentDir = Paths.get(repoPath, "content");
		StringBuilder relativePath = new StringBuilder("content");

		for (String categoryName : categoryPath.split("/")) {

			ArticleCategory category = articleCategoryRepository
					.findByUserIdAndCategoryName(userId, categoryName)
					.orElseThrow();

			String slug = category.getCategoryName();

			String title = category.getDisplayName() == null
					? category.getCategoryName()
					: category.getDisplayName();

			currentDir = currentDir.resolve(slug);

			relativePath.append("/").append(slug);

			Path index = currentDir.resolve("_index.md");

			if (!Files.exists(index)) {

				currentDir.toFile().mkdirs();

				String text = "---\n" +
						"title: \"" + title + "\"\n" +
						"description: \"\"\n" +
						"---\n";

				Files.write(index, text.getBytes(StandardCharsets.UTF_8));

				git.add()
						.addFilepattern(relativePath + "/_index.md")
						.call();
			}
		}
	}

	/**
	 * 記事のHugoパスを生成する
	 *
	 * 例：
	 * movie/batman/gadget/grapple-gun
	 */
	public String buildArticlePath(
			Long categoryGroupId,
			String slug) {

		String categoryPath = categoryRelationRepository
				.findByGroupId(categoryGroupId)
				.stream()
				.findFirst()
				.orElseThrow()
				.getCategoryPath();

		return categoryPath + "/" + slug;
	}

	/**
	 * 既存記事のHugoファイルを新しいカテゴリー経路へ移動する。
	 *
	 * 移動元はArticleに保存されたフルパス、
	 * 移動先はカテゴリー経路とslugを結合したフルパスを受け取る。
	 */
	public void moveArticle(
			Git git,
			String repoPath,
			String oldHugoPath,
			String newHugoPath)
			throws IOException, GitAPIException {

		// 移動元と移動先が同じ場合は何もしない。
		if (oldHugoPath.equals(newHugoPath)) {
			return;
		}

		Path oldPath = Paths.get(
				repoPath,
				"content",
				oldHugoPath + ".md");

		Path newPath = Paths.get(
				repoPath,
				"content",
				newHugoPath + ".md");

		if (!Files.exists(oldPath)) {
			throw new IOException(
					"移動元の記事ファイルが存在しません: " + oldPath);
		}

		// 移動先に別の記事が存在する場合は誤上書きを防止する。
		if (Files.exists(newPath)) {
			throw new IOException(
					"移動先の記事ファイルが既に存在します: " + newPath);
		}

		Files.createDirectories(newPath.getParent());

		Files.move(oldPath, newPath);

		// Gitインデックスに移動元の削除と移動先の追加を反映する。
		git.add()
				.addFilepattern("content/" + oldHugoPath + ".md")
				.call();

		git.add()
				.addFilepattern("content/" + newHugoPath + ".md")
				.call();
	}

	/**
	 * 生成済みテンプレートCSSをHugoリポジトリへ保存する。
	 */
	private void saveTemplateCss(
	        Git git,
	        String repoPath,
	        Map<String, String> rendered)
	        throws IOException, GitAPIException {

	    String css = rendered.get("css");

	    if (css == null || css.isBlank()) {
	        throw new IllegalStateException(
	                "テンプレートCSSを生成できませんでした。");
	    }

	    String cssFileName = rendered.get("cssFileName");

	    if (cssFileName == null || cssFileName.isBlank()) {
	        throw new IllegalStateException(
	                "テンプレートCSSのファイル名を取得できませんでした。");
	    }

	    Path cssDirectory = Paths.get(
	            repoPath,
	            "static",
	            "css",
	            "templates");

	    Files.createDirectories(cssDirectory);

	    Path cssPath = cssDirectory.resolve(cssFileName);

	    Files.writeString(
	            cssPath,
	            css,
	            StandardCharsets.UTF_8);

	    git.add()
	            .addFilepattern("static/css/templates")
	            .call();
	}

	/**
	 * 記事本文内の旧編集用テンプレートHTMLを投稿用HTMLに置き換える。
	 */
	private String replaceTemplateHtml(
			String content,
			String templateHtml) {

		if (content == null || content.isBlank()) {
			throw new IllegalStateException("記事本文が空です。");
		}

		Pattern openingPattern = Pattern.compile(
				"<div\\b[^>]*>",
				Pattern.CASE_INSENSITIVE);

		Matcher openingMatcher = openingPattern.matcher(content);

		int templateStart = -1;

		while (openingMatcher.find()) {

			String tag = openingMatcher.group();

			Matcher classMatcher = Pattern.compile(
					"\\bclass\\s*=\\s*(['\"])(.*?)\\1",
					Pattern.CASE_INSENSITIVE).matcher(tag);

			if (!classMatcher.find()) {
				continue;
			}

			String className = classMatcher.group(2);

			if (className.contains("template-grid")
					&& !className.contains("mbp-template")) {
				templateStart = openingMatcher.start();
				break;
			}
		}

		if (templateStart < 0) {
			throw new IllegalStateException(
					"記事本文に旧テンプレートHTMLが見つかりません。");
		}

		Pattern divPattern = Pattern.compile(
				"<div\\b[^>]*>|</div\\s*>",
				Pattern.CASE_INSENSITIVE);

		Matcher divMatcher = divPattern.matcher(content);

		divMatcher.region(templateStart, content.length());

		int depth = 0;
		int templateEnd = -1;

		while (divMatcher.find()) {

			String tag = divMatcher.group();

			if (tag.matches("(?is)</div\\s*>")) {
				depth--;

				if (depth == 0) {
					templateEnd = divMatcher.end();
					break;
				}
			} else {
				depth++;
			}
		}

		if (templateEnd < 0) {
			throw new IllegalStateException(
					"旧テンプレートHTMLの終了位置を特定できません。");
		}

		return content.substring(0, templateStart)
				+ templateHtml
				+ content.substring(templateEnd);
	}
}