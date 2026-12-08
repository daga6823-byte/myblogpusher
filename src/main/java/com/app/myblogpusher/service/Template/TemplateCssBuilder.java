/**
 * テンプレート専用CSSの生成を担当するビルダー
 *
 * テンプレート全体、行ごとの列幅、セル共通スタイル、セルごとのスタイルを生成する。
 * 値の検証・サイズ変換はTemplateCssUtil、文字の縁取りはTemplateTextStrokeUtilへ委譲する。
 */
package com.app.myblogpusher.service.Template;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;
import java.util.stream.Collectors;

import org.springframework.stereotype.Component;

import com.app.myblogpusher.entity.Template.TemplateCellEntity;
import com.app.myblogpusher.entity.Template.TemplateColumnEntity;
import com.app.myblogpusher.entity.Template.TemplateEntity;
import com.app.myblogpusher.entity.Template.TemplateRowEntity;
import com.app.myblogpusher.util.Template.TemplateCssUtil;
import com.app.myblogpusher.util.Template.TemplateTextStrokeUtil;

@Component
public class TemplateCssBuilder {

	/**
	 * テンプレート専用CSSを生成する。
	 */
	public String build(
			TemplateEntity template,
			List<TemplateRowEntity> rows,
			List<TemplateColumnEntity> columns,
			List<TemplateCellEntity> cells,
			String cssClass) {

		StringBuilder css = new StringBuilder();

		appendTemplateCss(css, template, rows, cssClass);
		appendRowCss(css, rows, columns, cssClass);
		appendCommonCellCss(css, cssClass);
		appendEachCellCss(css, cells, cssClass);

		return css.toString();
	}

	/**
	 * テンプレート全体のCSSを追加する。
	 */
	private void appendTemplateCss(
			StringBuilder css,
			TemplateEntity template,
			List<TemplateRowEntity> rows,
			String cssClass) {

		css.append(".").append(cssClass).append(" {");
		css.append("display:grid;");
		css.append("grid-template-columns:max-content;");
		css.append("grid-template-rows:")
				.append(generateRowSizes(rows))
				.append(";");
		css.append("position:relative;");
		css.append("width:fit-content;");
		css.append("box-sizing:border-box;");
		css.append("align-items:stretch;");
		css.append("background-repeat:no-repeat;");
		css.append("background-position:center;");
		css.append("background-size:cover;");

		TemplateCssUtil.appendCssProperty(
				css,
				"background-color",
				template.getBackgroundColor());

		css.append("}\n");
	}

	/**
	 * 行ごとの列幅のCSSを追加する。
	 */
	private void appendRowCss(
			StringBuilder css,
			List<TemplateRowEntity> rows,
			List<TemplateColumnEntity> columns,
			String cssClass) {

		Map<Integer, List<TemplateColumnEntity>> columnsByRow = columns.stream().collect(
				Collectors.groupingBy(
						TemplateColumnEntity::getRowNumber,
						TreeMap::new,
						Collectors.toList()));

		for (TemplateRowEntity row : rows) {
			Integer rowNumber = row.getRowNumber();

			List<TemplateColumnEntity> rowColumns = new ArrayList<>(
					columnsByRow.getOrDefault(rowNumber, List.of()));

			rowColumns.sort(
					Comparator.comparing(
							TemplateColumnEntity::getColumnNumber));

			css.append(".").append(cssClass)
					.append(" .mbp-row-")
					.append(rowNumber)
					.append(" {");

			css.append("display:grid;");
			css.append("grid-template-columns:");

			if (rowColumns.isEmpty()) {
				css.append("1fr");
			} else {
				for (int i = 0; i < rowColumns.size(); i++) {
					if (i > 0) {
						css.append(" ");
					}

					TemplateColumnEntity column = rowColumns.get(i);

					css.append(TemplateCssUtil.toGridSize(
							column.getWidth(),
							column.getWidthUnit()));
				}
			}

			css.append(";");
			css.append("grid-column:1;");
			css.append("grid-row:")
					.append(rows.indexOf(row) + 1)
					.append(";");
			css.append("min-width:0;");
			css.append("min-height:0;");
			css.append("box-sizing:border-box;");
			css.append("}\n");
		}
	}

	/**
	 * セル共通、空セル、行またぎ結合セル、IMAGEセルの画像枠のCSSを追加する。
	 */
	private void appendCommonCellCss(StringBuilder css, String cssClass) {

		// セル共通スタイル
		css.append(".").append(cssClass)
				.append(" .mbp-template-cell {");
		css.append("box-sizing:border-box;");
		css.append("min-width:0;");
		css.append("min-height:0;");
		css.append("overflow-wrap:anywhere;");
		css.append("white-space:pre-wrap;");
		css.append("border:none;");
		css.append("outline:none;");
		css.append("background-color:transparent;");
		css.append("font-size:10px;");
		css.append("font-weight:normal;");
		css.append("}\n");

		// 空セル
		css.append(".").append(cssClass)
				.append(" .mbp-template-cell.empty {");
		css.append("background-color:transparent;");
		css.append("}\n");

		// 行またぎ結合セル
		css.append(".").append(cssClass)
				.append(" .mbp-template-merged-cell {");
		css.append("position:absolute;");
		css.append("box-sizing:border-box;");
		css.append("min-width:0;");
		css.append("min-height:0;");
		css.append("}\n");

		// IMAGEセルの画像配置枠
		css.append(".").append(cssClass)
				.append(" .mbp-template-image-placeholder {");
		css.append("width:100%;");
		css.append("height:100%;");
		css.append("min-width:0;");
		css.append("min-height:0;");
		css.append("box-sizing:border-box;");
		css.append("display:flex;");
		css.append("align-items:center;");
		css.append("justify-content:center;");
		css.append("border:none;");
		css.append("overflow:hidden;");
		css.append("}\n");

		// 記事に割り当てられた画像
		css.append(".").append(cssClass)
				.append(" .mbp-template-image-placeholder img {");
		css.append("display:block;");
		css.append("max-width:100%;");
		css.append("max-height:100%;");
		css.append("width:auto;");
		css.append("height:auto;");
		css.append("object-fit:contain;");
		css.append("}\n");
	}

	/**
	 * セルごとのスタイルを追加する。
	 */
	private void appendEachCellCss(
			StringBuilder css,
			List<TemplateCellEntity> cells,
			String cssClass) {

		for (TemplateCellEntity cell : cells) {

			css.append(".").append(cssClass)
					.append(" .mbp-cell-")
					.append(cell.getCellId())
					.append(" {");

			appendCellPosition(css, cell);

			TemplateCssUtil.appendCssProperty(
					css,
					"background-color",
					cell.getBackgroundColor());

			TemplateCssUtil.appendCssProperty(
					css,
					"color",
					cell.getTextColor());

			TemplateCssUtil.appendCssProperty(
					css,
					"font-weight",
					cell.getFontWeight());

			appendCellAlign(css, cell);

			TemplateTextStrokeUtil.appendTextStrokeShadow(css, cell);

			if (cell.getFontSize() != null) {
				css.append("font-size:")
						.append(cell.getFontSize().toPlainString())
						.append("px;");
			}

			if (cell.getPadding() != null) {
				css.append("padding:")
						.append(cell.getPadding().toPlainString())
						.append(TemplateCssUtil.validUnit(cell.getPaddingUnit(), "px"))
						.append(";");
			}

			css.append("}\n");

			appendCellImageCss(css, cell, cssClass);
		}
	}

	/**
	 * セルの配置(grid-row / grid-column)を追加する。
	 */
	private void appendCellPosition(StringBuilder css, TemplateCellEntity cell) {

		boolean merged = cell.getRowSpan() != null
				&& cell.getRowSpan() > 1;

		if (merged) {
			// 行またぎセルの座標はプレビュー側で設定する。
			css.append("grid-row:auto;");
			css.append("grid-column:auto;");
		} else {
			// 通常セルは行グリッドの1行目に配置する。
			css.append("grid-row:1;");
			css.append("grid-column:")
					.append(cell.getColumnNumber())
					.append(" / span ")
					.append(cell.getColumnSpan() != null
							? cell.getColumnSpan()
							: 1)
					.append(";");
		}
	}

	/**
	 * セルの文字配置・縦配置(flex)を追加する。
	 */
	private void appendCellAlign(StringBuilder css, TemplateCellEntity cell) {

		String cellTextAlign = cell.getTextAlign();
		String cellVerticalAlign = cell.getVerticalAlign();

		if (cellTextAlign == null && cellVerticalAlign == null) {
			return;
		}

		css.append("display:flex;");

		if ("CENTER".equalsIgnoreCase(cellTextAlign)) {
			css.append("justify-content:center;");
		} else if ("RIGHT".equalsIgnoreCase(cellTextAlign)) {
			css.append("justify-content:flex-end;");
		} else {
			css.append("justify-content:flex-start;");
		}

		if ("MIDDLE".equalsIgnoreCase(cellVerticalAlign)
				|| "CENTER".equalsIgnoreCase(cellVerticalAlign)) {
			css.append("align-items:center;");
		} else if ("BOTTOM".equalsIgnoreCase(cellVerticalAlign)) {
			css.append("align-items:flex-end;");
		} else {
			css.append("align-items:flex-start;");
		}
	}

	/**
	 * セル内画像のサイズを追加する。
	 */
	private void appendCellImageCss(
			StringBuilder css,
			TemplateCellEntity cell,
			String cssClass) {

		if (cell.getImageWidth() == null
				&& cell.getImageHeight() == null) {
			return;
		}

		css.append(".").append(cssClass)
				.append(" .mbp-cell-")
				.append(cell.getCellId())
				.append(" img {");

		css.append("max-width:100%;");
		css.append("max-height:100%;");
		css.append("object-fit:contain;");

		TemplateCssUtil.appendPixelSize(css, "width", cell.getImageWidth());
		TemplateCssUtil.appendPixelSize(css, "height", cell.getImageHeight());

		css.append("}\n");
	}

	/**
	 * 行の高さをCSS Grid用の値に変換する。
	 */
	private String generateRowSizes(List<TemplateRowEntity> rows) {

		if (rows.isEmpty()) {
			return "auto";
		}

		StringBuilder sizes = new StringBuilder();

		for (TemplateRowEntity row : rows) {
			if (sizes.length() > 0) {
				sizes.append(" ");
			}

			sizes.append(TemplateCssUtil.toGridSize(
					row.getHeight(),
					row.getHeightUnit()));
		}

		return sizes.toString();
	}
}