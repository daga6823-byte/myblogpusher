/**
 * 記事本文へのテンプレート反映を担当する。
 *
 * 描画に必要な設定取得はHugoTemplateRenderContextServiceに委譲し、
 * TemplateRenderServiceの結果で本文を置き換える。
 */
package com.app.myblogpusher.service.Hugo;

import java.util.Map;

import org.springframework.stereotype.Service;

import com.app.myblogpusher.entity.Article.ArticleEntity;
import com.app.myblogpusher.service.Template.TemplateRenderService;
import com.app.myblogpusher.util.HugoTemplateHtmlReplacer;
import com.app.myblogpusher.util.Template.TemplateCssUtil;

import lombok.RequiredArgsConstructor;

@Service
@RequiredArgsConstructor
public class HugoTemplateApplyService {

	private final TemplateRenderService templateRenderService;
	private final HugoTemplateRenderContextService renderContextService;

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

		HugoTemplateRenderContextService.RenderContext context = renderContextService.load(article, workId);

		Map<String, String> rendered = templateRenderService.generate(
				article.getUserId(),
				templateId,
				context.backgroundImageUrl(),
				context.cells(),
				article.getArticleId(),
				true);

		String templateHtml = rendered.get("html");

		if (templateHtml == null || templateHtml.isBlank()) {
			throw new IllegalStateException(
					"テンプレートHTMLを生成できませんでした。templateId=" + templateId);
		}

		String updatedContent = HugoTemplateHtmlReplacer.replace(
				content,
				templateHtml);

		String backgroundColor = context.backgroundColor();

		if (backgroundColor != null
				&& !backgroundColor.isBlank()
				&& TemplateCssUtil.isSafeCssValue(backgroundColor)) {
			rendered.put(
					"css",
					rendered.get("css")
							+ "\n.mbp-template-" + templateId
							+ " { background-color: "
							+ backgroundColor + "; }\n");
		}

		return new TemplateApplyResult(updatedContent, rendered);
	}
}