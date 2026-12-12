/**
 * Hugoの記事ファイル生成の窓口となるサービス
 *
 * 記事Markdownの作成の流れを制御し、
 * _index.mdの生成はHugoCategoryIndexService、
 * テンプレートの反映はHugoTemplateApplyService、
 * テンプレートCSSの保存はHugoTemplateCssWriter、
 * 記事の移動はHugoArticleMoveService、
 * Hugoパスの生成はHugoArticlePathServiceへ委譲する。
 */
package com.app.myblogpusher.service.Facade;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.Map;

import org.eclipse.jgit.api.Git;
import org.eclipse.jgit.api.errors.GitAPIException;
import org.springframework.stereotype.Service;

import com.app.myblogpusher.entity.Article.ArticleEntity;
import com.app.myblogpusher.service.Hugo.HugoArticleMoveService;
import com.app.myblogpusher.service.Hugo.HugoArticlePathService;
import com.app.myblogpusher.service.Hugo.HugoCategoryIndexService;
import com.app.myblogpusher.service.Hugo.HugoTemplateApplyService;
import com.app.myblogpusher.service.Hugo.HugoTemplateCssWriter;
import com.app.myblogpusher.util.HugoFrontMatterUtil;

import lombok.RequiredArgsConstructor;

@Service
@RequiredArgsConstructor
public class HugoFacadeService {

	private final HugoCategoryIndexService hugoCategoryIndexService;
	private final HugoTemplateApplyService hugoTemplateApplyService;
	private final HugoTemplateCssWriter hugoTemplateCssWriter;
	private final HugoArticleMoveService hugoArticleMoveService;
	private final HugoArticlePathService hugoArticlePathService;

	/**
	 * 記事Markdownと記事専用CSSを作成する。
	 *
	 * @return 記事専用CSSの保存先。テンプレート未使用時はnull
	 */
	public String createArticle(
			Git git,
			String repoPath,
			ArticleEntity article,
			String slug,
			Long workId)
			throws IOException, GitAPIException {

		String categoryPath = article.getHugoPath();
		validateRelativeHugoPath(categoryPath);
		validateSlug(slug);

		String hugoPath = categoryPath + "/" + slug;
		Path contentPath = resolveContentPath(repoPath, hugoPath);

		hugoCategoryIndexService.createCategoryIndexesRecursively(
				git,
				repoPath,
				categoryPath,
				article.getUserId());

		Files.createDirectories(contentPath.getParent());

		String content = article.getContent();
		Map<String, String> rendered = null;
		String cssPath = null;

		if (article.getTemplateId() != null) {
			HugoTemplateApplyService.TemplateApplyResult result = hugoTemplateApplyService.apply(article, content,
					workId);

			content = result.content();
			rendered = result.rendered();
		}

		if (rendered != null) {
			cssPath = hugoTemplateCssWriter.save(
					git,
					repoPath,
					contentPath,
					rendered);

			content = HugoFrontMatterUtil.appendTemplateCss(
					content,
					cssPath);
		}

		Files.write(
				contentPath,
				content.getBytes(StandardCharsets.UTF_8));

		git.add()
				.addFilepattern(".")
				.call();

		return cssPath;
	}

	/**
	 * 記事のHugoパスを生成する。
	 */
	public String buildArticlePath(
			Long categoryGroupId,
			String slug) {

		validateSlug(slug);
		return hugoArticlePathService.buildArticlePath(categoryGroupId, slug);
	}

	/**
	 * 既存記事のHugoファイルを新しいカテゴリー経路へ移動する。
	 */
	public void moveArticle(
			Git git,
			String repoPath,
			String oldHugoPath,
			String newHugoPath)
			throws IOException, GitAPIException {

		validateContentPath(repoPath, oldHugoPath);
		validateContentPath(repoPath, newHugoPath);

		hugoArticleMoveService.moveArticle(
				git,
				repoPath,
				oldHugoPath,
				newHugoPath);
	}

	private Path resolveContentPath(String repoPath, String hugoPath) {
		validateRelativeHugoPath(hugoPath);

		Path contentRoot = Paths.get(repoPath, "content")
				.toAbsolutePath()
				.normalize();

		Path contentPath = contentRoot
				.resolve(hugoPath + ".md")
				.normalize();

		if (!contentPath.startsWith(contentRoot)) {
			throw new IllegalArgumentException(
					"記事パスはcontentディレクトリ内に指定してください。");
		}

		return contentPath;
	}

	private void validateContentPath(String repoPath, String hugoPath) {
		resolveContentPath(repoPath, hugoPath);
	}

	private void validateSlug(String slug) {
		if (slug == null
				|| slug.isBlank()
				|| slug.contains("/")
				|| slug.contains("\\")) {
			throw new IllegalArgumentException("記事slugが不正です。");
		}

		validateRelativeHugoPath(slug);
	}

	private void validateRelativeHugoPath(String hugoPath) {
		if (hugoPath == null
				|| hugoPath.isBlank()
				|| hugoPath.startsWith("/")
				|| hugoPath.contains("\\")
				|| hugoPath.contains(":")
				|| hugoPath.chars().anyMatch(Character::isISOControl)) {
			throw new IllegalArgumentException("記事パスが不正です。");
		}

		for (String segment : hugoPath.split("/", -1)) {
			if (segment.isBlank()
					|| ".".equals(segment)
					|| "..".equals(segment)) {
				throw new IllegalArgumentException("記事パスが不正です。");
			}
		}
	}
}