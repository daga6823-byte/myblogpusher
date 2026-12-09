/**
 * 記事へのテンプレート反映を担当するサービス
 *
 * テンプレートのHTML・CSSを生成し、記事本文の旧テンプレートHTMLを置き換え、
 * Front Matterへテンプレート参照CSSを設定する。
 * 置換はHugoTemplateHtmlReplacer、Front Matterの更新はHugoFrontMatterUtilへ委譲する。
 */

package com.app.myblogpusher.service.Hugo;

import java.util.List;
import java.util.Map;

import org.springframework.stereotype.Service;

import com.app.myblogpusher.entity.Article.ArticleEntity;
import com.app.myblogpusher.entity.Article.ArticleTemplateCellEntity;
import com.app.myblogpusher.service.Article.ArticleTemplateCellService;
import com.app.myblogpusher.service.Image.ImageAssetQueryService;
import com.app.myblogpusher.service.Template.TemplateRenderService;
import com.app.myblogpusher.util.HugoFrontMatterUtil;
import com.app.myblogpusher.util.HugoTemplateHtmlReplacer;

import lombok.RequiredArgsConstructor;

@Service
@RequiredArgsConstructor
public class HugoTemplateApplyService {

	private final TemplateRenderService templateRenderService;

	private final ImageAssetQueryService imageAssetQueryService;

	private final ArticleTemplateCellService articleTemplateCellService;

	/**
	 * テンプレート反映後の本文と、生成したHTML・CSSの情報
	 *
	 * renderedにはcss、cssFileName、htmlが入る。
	 */
	public record TemplateApplyResult(
			String content,
			Map<String, String> rendered) {
	}

	/**
	 * 記事本文へテンプレートを反映する。
	 */
	public TemplateApplyResult apply(
	        ArticleEntity article,
	        String content,
	        Long workId) {

		Long templateId = article.getTemplateId();

		String backgroundImageUrl = null;

		if (article.getTemplateBackgroundImageAssetId() != null) {
			backgroundImageUrl = imageAssetQueryService.getImageUrl(
					article.getUserId(),
					article.getTemplateBackgroundImageAssetId());
		}

		List<ArticleTemplateCellEntity> cells = articleTemplateCellService.findByArticleId(
				article.getUserId(),
				article.getArticleId());

		Map<String, String> rendered =
		        templateRenderService.generate(
		        		article.getUserId(),
		                article.getTemplateId(),
		                backgroundImageUrl,
		                cells,
		                article.getArticleId());

		String templateHtml = rendered.get("html");

		if (templateHtml == null || templateHtml.isBlank()) {
			throw new IllegalStateException(
					"テンプレートHTMLを生成できませんでした。templateId=" + templateId);
		}

		String updatedContent = HugoTemplateHtmlReplacer.replace(content, templateHtml);

		String cssFileName = rendered.get("cssFileName");

		if (cssFileName == null || cssFileName.isBlank()) {
			throw new IllegalStateException(
					"テンプレートCSSファイル名が取得できません。");
		}

		updatedContent = HugoFrontMatterUtil.appendTemplateCss(
				updatedContent,
				cssFileName);

		return new TemplateApplyResult(updatedContent, rendered);
	}
}