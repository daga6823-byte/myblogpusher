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
import java.util.LinkedHashSet;
import java.util.Map;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import org.eclipse.jgit.api.Git;
import org.eclipse.jgit.api.errors.GitAPIException;
import org.springframework.stereotype.Service;

import com.app.myblogpusher.entity.Article.ArticleCategory;
import com.app.myblogpusher.entity.Article.ArticleEntity;
import com.app.myblogpusher.repository.CategoryRelationRepository;
import com.app.myblogpusher.repository.Article.ArticleCategoryRepository;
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

		// カテゴリー経路とslugを結合して記事ファイルのパスを生成する。
		String hugoPath = article.getHugoPath() + "/" + slug;

		Path contentPath = Paths.get(
				repoPath,
				"content",
				hugoPath + ".md");

		contentPath.getParent().toFile().mkdirs();

		String content = article.getContent();

		// 記事に設定された背景画像をテンプレートHTMLへ反映する。
		if (article.getTemplateBackgroundImageAssetId() != null) {

			String backgroundImageUrl = imageAssetQueryService.getImageUrl(
					article.getUserId(),
					article.getTemplateBackgroundImageAssetId());

			content = applyTemplateBackgroundImage(
					content,
					backgroundImageUrl);
		}

		Files.write(
				contentPath,
				content.getBytes(StandardCharsets.UTF_8));

		git.add().addFilepattern("content").call();

		saveTemplateCss(git, repoPath, article);
	}

	/**
	 * 記事本文内のテンプレートに記事固有の背景画像を設定する。
	 *
	 * 既存のstyle属性にある背景画像を置き換え、
	 * その他のインラインスタイルは維持する。
	 */
	private String applyTemplateBackgroundImage(
			String content,
			String backgroundImageUrl) {

		if (content == null || content.isBlank()
				|| backgroundImageUrl == null || backgroundImageUrl.isBlank()) {
			return content;
		}

		String escapedUrl = backgroundImageUrl
				.replace("&", "&amp;")
				.replace("\"", "&quot;")
				.replace("<", "&lt;")
				.replace(">", "&gt;");

		Pattern templatePattern = Pattern.compile(
				"<div\\b(?=[^>]*\\bclass\\s*=\\s*\"[^\"]*\\bmbp-template\\b[^\"]*\")[^>]*>",
				Pattern.CASE_INSENSITIVE);

		Matcher templateMatcher = templatePattern.matcher(content);
		StringBuffer result = new StringBuffer();

		while (templateMatcher.find()) {

			String tag = templateMatcher.group();

			Pattern stylePattern = Pattern.compile(
					"\\sstyle\\s*=\\s*\"([^\"]*)\"",
					Pattern.CASE_INSENSITIVE);

			Matcher styleMatcher = stylePattern.matcher(tag);

			String backgroundStyle = "background-image: url(&quot;" + escapedUrl + "&quot;);";

			String updatedTag;

			if (styleMatcher.find()) {

				String existingStyle = styleMatcher.group(1);

				existingStyle = existingStyle.replaceAll(
						"(?i)background-image\\s*:[^;]*(;|$)",
						"");

				String updatedStyle = existingStyle;

				if (!updatedStyle.isBlank()
						&& !updatedStyle.trim().endsWith(";")) {
					updatedStyle += ";";
				}

				updatedStyle += backgroundStyle;

				updatedTag = styleMatcher.replaceFirst(
						Matcher.quoteReplacement(
								" style=\"" + updatedStyle + "\""));

			} else {

				updatedTag = tag.substring(0, tag.length() - 1)
						+ " style=\"" + backgroundStyle + "\">";
			}

			templateMatcher.appendReplacement(
					result,
					Matcher.quoteReplacement(updatedTag));
		}

		templateMatcher.appendTail(result);

		return result.toString();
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
	 * 記事で使用するテンプレートのCSSをHugoリポジトリへ保存する。
	 *
	 * 記事本文からテンプレートIDを抽出し、最新のテンプレート定義からCSSを生成する。
	 * Gitへの追加のみ行い、コミットとPushは記事投稿処理に委譲する。
	 */
	private void saveTemplateCss(Git git, String repoPath, ArticleEntity article)
			throws IOException, GitAPIException {

		Pattern pattern = Pattern.compile("mbp-template-(\\d+)");
		Matcher matcher = pattern.matcher(article.getContent());

		Set<Long> templateIds = new LinkedHashSet<>();

		while (matcher.find()) {
			templateIds.add(Long.valueOf(matcher.group(1)));
		}

		if (templateIds.isEmpty()) {
			return;
		}

		Path cssDirectory = Paths.get(repoPath, "static", "css", "templates");
		Files.createDirectories(cssDirectory);

		for (Long templateId : templateIds) {

			Map<String, String> rendered = templateRenderService.generate(
			        article.getUserId(),
			        templateId);

			String css = rendered.get("css");

			if (css == null || css.isBlank()) {
				throw new IllegalStateException(
						"テンプレートCSSを生成できませんでした。templateId=" + templateId);
			}

			String cssFileName = rendered.get("cssFileName");

			if (cssFileName == null || cssFileName.isBlank()) {
				throw new IllegalStateException(
						"テンプレートCSSのファイル名を取得できませんでした。templateId=" + templateId);
			}

			Path cssPath = cssDirectory.resolve(cssFileName);

			Files.writeString(cssPath, css, StandardCharsets.UTF_8);
		}

		git.add()
				.addFilepattern("static/css/templates")
				.call();
	}
}