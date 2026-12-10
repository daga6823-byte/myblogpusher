/**
 * 記事へのテンプレート反映を担当するサービス
 *
 * テンプレートのHTML・CSSを生成し、記事本文の旧テンプレートHTMLを置き換える。
 * 記事用CSSのFront Matter設定は、保存先が確定した後にHugoFacadeServiceで行う。
 */

package com.app.myblogpusher.service.Hugo;

import java.util.List;
import java.util.Map;
import java.util.Optional;

import org.springframework.stereotype.Service;

import com.app.myblogpusher.entity.Article.ArticleEntity;
import com.app.myblogpusher.entity.Article.ArticleTemplateCellEntity;
import com.app.myblogpusher.entity.Article.ArticleTemplateEntity;
import com.app.myblogpusher.service.Article.ArticleTemplateCellService;
import com.app.myblogpusher.service.Article.ArticleTemplateService;
import com.app.myblogpusher.service.Image.ImageAssetQueryService;
import com.app.myblogpusher.service.Template.TemplateRenderService;
import com.app.myblogpusher.util.HugoTemplateHtmlReplacer;
import com.app.myblogpusher.util.Template.TemplateCssUtil;

import lombok.RequiredArgsConstructor;

@Service
@RequiredArgsConstructor
public class HugoTemplateApplyService {

    private final TemplateRenderService templateRenderService;

    private final ImageAssetQueryService imageAssetQueryService;

    private final ArticleTemplateCellService articleTemplateCellService;

    private final ArticleTemplateService articleTemplateService;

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

        List<ArticleTemplateCellEntity> cells;

        if (workId != null) {
            cells = articleTemplateCellService.findByWorkId(
                    article.getUserId(),
                    workId);
        } else if (article.getArticleId() != null) {
            cells = articleTemplateCellService.findByArticleId(
                    article.getUserId(),
                    article.getArticleId());
        } else {
            cells = List.of();
        }

        Map<String, String> rendered = templateRenderService.generate(
                article.getUserId(),
                templateId,
                backgroundImageUrl,
                cells,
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

        Optional<ArticleTemplateEntity> articleTemplate;

        if (workId != null) {
            articleTemplate = articleTemplateService.findByWorkId(
                    article.getUserId(),
                    workId);
        } else if (article.getArticleId() != null) {
            articleTemplate = articleTemplateService.findByArticleId(
                    article.getUserId(),
                    article.getArticleId());
        } else {
            articleTemplate = Optional.empty();
        }

        String backgroundColor = articleTemplate
                .map(ArticleTemplateEntity::getBackgroundColor)
                .orElse(null);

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