/**
 * テンプレートのHTML・CSS生成の窓口となるサービス
 *
 * DBに保存されたテンプレート、行、列、セルの情報を取得し、
 * HTML生成はTemplateHtmlBuilder、CSS生成はTemplateCssBuilderへ委譲する。
 *
 * 画像URLは既存のImageAssetQueryServiceから取得する(HTML生成側で使用)。
 */
package com.app.myblogpusher.service.Template;

import java.util.HashMap;
import java.util.List;
import java.util.Map;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.app.myblogpusher.entity.Article.ArticleTemplateCellEntity;
import com.app.myblogpusher.entity.Template.TemplateCellEntity;
import com.app.myblogpusher.entity.Template.TemplateColumnEntity;
import com.app.myblogpusher.entity.Template.TemplateEntity;
import com.app.myblogpusher.entity.Template.TemplateRowEntity;
import com.app.myblogpusher.service.Facade.TemplateLayoutFacadeService;
import com.app.myblogpusher.util.Template.TemplateCssUtil;

import lombok.RequiredArgsConstructor;

@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class TemplateRenderService {

    private final TemplateService templateService;
    private final TemplateLayoutFacadeService templateLayoutFacadeService;
    private final TemplateHtmlBuilder templateHtmlBuilder;
    private final TemplateCssBuilder templateCssBuilder;

    /**
     * テンプレートのHTMLとCSSを生成する。
     */
    public Map<String, String> generate(Long userId, Long templateId) {
        return generate(userId, templateId, null);
    }

    /**
     * 記事ごとの背景画像を反映してHTML・CSSを生成する。
     */
    public Map<String, String> generate(
            Long userId,
            Long templateId,
            String backgroundImageUrl) {

        return generate(
                userId,
                templateId,
                backgroundImageUrl,
                List.of());
    }

    /**
     * 記事固有のセル設定を反映してHTML・CSSを生成する。
     */
    public Map<String, String> generate(
            Long userId,
            Long templateId,
            String backgroundImageUrl,
            List<ArticleTemplateCellEntity> articleCells) {

        return generate(
                userId,
                templateId,
                backgroundImageUrl,
                articleCells,
                null);
    }

    /**
     * 記事IDを指定して記事専用HTML・CSSを生成する。
     */
    public Map<String, String> generate(
            Long userId,
            Long templateId,
            String backgroundImageUrl,
            List<ArticleTemplateCellEntity> articleCells,
            Long articleId) {

        return generate(
                userId,
                templateId,
                backgroundImageUrl,
                articleCells,
                articleId,
                articleId != null);
    }

    /**
     * 記事専用CSSかどうかを指定してHTML・CSSを生成する。
     *
     * 投稿前は記事IDがまだないため、articleSpecificを明示して呼び出す。
     */
    public Map<String, String> generate(
            Long userId,
            Long templateId,
            String backgroundImageUrl,
            List<ArticleTemplateCellEntity> articleCells,
            Long articleId,
            boolean articleSpecific) {

        TemplateEntity template = templateService.getTemplate(userId, templateId);

        List<TemplateRowEntity> rows =
                templateLayoutFacadeService.getRows(templateId);

        List<TemplateColumnEntity> columns =
                templateLayoutFacadeService.getColumns(templateId);

        List<TemplateCellEntity> cells =
                templateLayoutFacadeService.getCells(templateId);

        Map<Long, ArticleTemplateCellEntity> articleCellMap =
                new HashMap<>();

        if (articleCells != null) {
            for (ArticleTemplateCellEntity articleCell : articleCells) {
                articleCellMap.put(
                        articleCell.getCellId(),
                        articleCell);
            }
        }

        String cssFileName =
                articleSpecific && articleId != null
                        ? TemplateCssUtil.generateArticleCssFileName(
                                template,
                                articleId)
                        : TemplateCssUtil.generateCssFileName(template);

        String html = templateHtmlBuilder.build(
                rows,
                cells,
                backgroundImageUrl,
                articleCellMap,
                userId);

        String css = templateCssBuilder.build(
                template,
                rows,
                columns,
                cells,
                articleCellMap,
                articleSpecific);

        Map<String, String> result = new HashMap<>();
        result.put("html", html);
        result.put("css", css);
        result.put("cssFileName", cssFileName);

        return result;
    }
}