/**
 * テンプレートのHTML生成を担当するビルダー
 *
 * テンプレート全体、行ごとのグリッド、通常セル、行またぎ結合セルのHTMLを生成する。
 * IMAGEセルの画像URLは、ImageAssetQueryServiceから取得する。
 */
package com.app.myblogpusher.service.Template;

import java.util.List;
import java.util.Map;

import org.springframework.stereotype.Component;

import com.app.myblogpusher.entity.Article.ArticleTemplateCellEntity;
import com.app.myblogpusher.entity.Template.TemplateCellEntity;
import com.app.myblogpusher.entity.Template.TemplateRowEntity;
import com.app.myblogpusher.service.Image.ImageAssetQueryService;
import com.app.myblogpusher.util.Template.TemplateHtmlEscapeUtil;

import lombok.RequiredArgsConstructor;

@Component
@RequiredArgsConstructor
public class TemplateHtmlBuilder {

	private final ImageAssetQueryService imageAssetQueryService;

	/**
	 * テンプレート全体とセルのHTMLを生成する。
	 *
	 * 通常セルは行ごとのグリッドに配置する。
	 * 行またぎ結合セルは親グリッド上に配置する。
	 */
	public String build(
			List<TemplateRowEntity> rows,
			List<TemplateCellEntity> cells,
			String cssClass,
			String backgroundImageUrl,
			Map<Long, ArticleTemplateCellEntity> articleCellMap,
			Long userId) {

		StringBuilder html = new StringBuilder();

		html.append("<div class=\"mbp-template ")
				.append(cssClass)
				.append("\"");

		if (backgroundImageUrl != null && !backgroundImageUrl.isBlank()) {
			html.append(" style=\"background-image: url(&quot;")
					.append(TemplateHtmlEscapeUtil.escapeHtml(backgroundImageUrl))
					.append("&quot;);\"");
		}

		html.append(">");

		appendRows(html, rows, cells, articleCellMap, userId);
		appendMergedCells(html, cells, articleCellMap, userId);

		html.append("</div>");

		return html.toString();
	}

	/**
	 * 通常セルを行ごとのグリッドに配置する。
	 */
	private void appendRows(
			StringBuilder html,
			List<TemplateRowEntity> rows,
			List<TemplateCellEntity> cells,
			Map<Long, ArticleTemplateCellEntity> articleCellMap,
			Long userId) {

		for (TemplateRowEntity row : rows) {
			Integer rowNumber = row.getRowNumber();

			html.append("<div class=\"mbp-template-row mbp-row-")
					.append(rowNumber)
					.append("\" data-row-number=\"")
					.append(rowNumber)
					.append("\">");

			for (TemplateCellEntity cell : cells) {
				if (!rowNumber.equals(cell.getRowNumber())) {
					continue;
				}

				if (cell.getRowSpan() != null && cell.getRowSpan() > 1) {
					continue;
				}

				appendCellHtml(html, cell, articleCellMap, userId);
			}

			html.append("</div>");
		}
	}

	/**
	 * 行またぎ結合セルを親グリッドに配置する。
	 */
	private void appendMergedCells(
			StringBuilder html,
			List<TemplateCellEntity> cells,
			Map<Long, ArticleTemplateCellEntity> articleCellMap,
			Long userId) {

		for (TemplateCellEntity cell : cells) {
			if (cell.getRowSpan() == null || cell.getRowSpan() <= 1) {
				continue;
			}

			html.append("<div class=\"mbp-template-cell ")
					.append(getCellTypeClass(cell))
					.append(" mbp-cell-")
					.append(cell.getCellId())
					.append(" mbp-template-merged-cell\"")
					.append(" data-row-number=\"")
					.append(cell.getRowNumber())
					.append("\" data-column-number=\"")
					.append(cell.getColumnNumber())
					.append("\" data-row-span=\"")
					.append(cell.getRowSpan())
					.append("\" data-column-span=\"")
					.append(cell.getColumnSpan())
					.append("\">");

			appendCellContent(html, cell, articleCellMap, userId);

			html.append("</div>");
		}
	}

	/**
	 * 通常セルのHTMLを生成する。
	 */
	private void appendCellHtml(
			StringBuilder html,
			TemplateCellEntity cell,
			Map<Long, ArticleTemplateCellEntity> articleCellMap,
			Long userId) {

		html.append("<div class=\"mbp-template-cell ")
				.append(getCellTypeClass(cell))
				.append(" mbp-cell-")
				.append(cell.getCellId())
				.append("\"")
				.append(" data-row-number=\"")
				.append(cell.getRowNumber())
				.append("\" data-column-number=\"")
				.append(cell.getColumnNumber())
				.append("\" data-row-span=\"")
				.append(cell.getRowSpan())
				.append("\" data-column-span=\"")
				.append(cell.getColumnSpan())
				.append("\">");

		appendCellContent(html, cell, articleCellMap, userId);

		html.append("</div>");
	}

	/**
	 * セル種別に対応するCSSクラス名を取得する。
	 */
	private String getCellTypeClass(TemplateCellEntity cell) {

		if (cell.getCellType() == null) {
			return "unknown";
		}

		return cell.getCellType().toLowerCase();
	}

	/**
	 * セルの内容を生成する。
	 */
	private void appendCellContent(
			StringBuilder html,
			TemplateCellEntity cell,
			Map<Long, ArticleTemplateCellEntity> articleCellMap,
			Long userId) {

		String cellType = cell.getCellType();

		ArticleTemplateCellEntity articleCell = articleCellMap.get(cell.getCellId());

		if ("TEXT".equals(cellType)) {

			html.append(TemplateHtmlEscapeUtil.escapeHtmlWithLineBreaks(
					cell.getCellContent()));

		} else if ("VARIABLE".equals(cellType)) {

			if (articleCell != null) {
				html.append(TemplateHtmlEscapeUtil.escapeHtmlWithLineBreaks(
						articleCell.getVariableValue()));
			}

		} else if ("EMPTY".equals(cellType)) {
			// 位置調整用の空セル。要素は残す。

		} else if ("IMAGE".equals(cellType)) {

			html.append("<div class=\"mbp-template-image-placeholder\"")
					.append(" data-template-image-cell=\"")
					.append(cell.getCellId())
					.append("\">");

			if (articleCell != null
					&& articleCell.getImageAssetId() != null) {

				String imageUrl = imageAssetQueryService.getImageUrl(
						userId,
						articleCell.getImageAssetId());

				html.append("<img src=\"")
						.append(TemplateHtmlEscapeUtil.escapeHtml(imageUrl))
						.append("\" alt=\"\">");
			}

			html.append("</div>");
		}
	}
}