
/**
 * テンプレート専用CSSの生成を担当するビルダー
 *
 * テンプレート全体、行ごとの列幅、セルごとのスタイルを生成する。
 * 共通のレイアウト・装飾はtemplate.cssで管理し、
 * DBに保存された可変値のみをここで生成する。
 *
 * 値の検証・サイズ変換はTemplateCssUtil、
 * 文字の縁取りはTemplateTextStrokeUtilへ委譲する。
 */
package com.app.myblogpusher.service.Template;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;
import java.util.stream.Collectors;

import org.springframework.stereotype.Component;

import com.app.myblogpusher.entity.Article.ArticleTemplateCellEntity;
import com.app.myblogpusher.entity.Template.TemplateCellEntity;
import com.app.myblogpusher.entity.Template.TemplateColumnEntity;
import com.app.myblogpusher.entity.Template.TemplateEntity;
import com.app.myblogpusher.entity.Template.TemplateRowEntity;
import com.app.myblogpusher.util.Template.TemplateCssUtil;
import com.app.myblogpusher.util.Template.TemplateTextStrokeUtil;

@Component
public class TemplateCssBuilder {

	/**
	 * テンプレート固有のCSSを生成する。
	 */
	public String build(
			TemplateEntity template,
			List<TemplateRowEntity> rows,
			List<TemplateColumnEntity> columns,
			List<TemplateCellEntity> cells) {

		return build(
				template,
				rows,
				columns,
				cells,
				Map.of(),
				false);
	}

	/**
	 * 記事固有の変数値に合わせたCSSを生成する。
	 */
	public String build(
			TemplateEntity template,
			List<TemplateRowEntity> rows,
			List<TemplateColumnEntity> columns,
			List<TemplateCellEntity> cells,
			Map<Long, ArticleTemplateCellEntity> articleCellMap,
			boolean articleSpecific) {

		StringBuilder css = new StringBuilder();

		Set<String> expandableColumns = articleSpecific
				? getExpandableColumns(cells, articleCellMap)
				: Set.of();

		appendTemplateCss(css, template, rows);
		appendRowCss(css, rows, columns, expandableColumns);
		appendEachCellCss(css, cells, articleCellMap, articleSpecific);

		if (articleSpecific) {
			appendArticleAdjacentTextCss(css, cells, articleCellMap);
		}

		return css.toString();
	}

	/**
	 * テンプレート全体のCSSを追加する。
	 */
	private void appendTemplateCss(
			StringBuilder css,
			TemplateEntity template,
			List<TemplateRowEntity> rows) {

		css.append(".template-grid {");
		css.append("display:grid;");
		css.append("grid-template-columns:max-content;");
		css.append("grid-template-rows:")
				.append(generateRowSizes(rows))
				.append(";");
		css.append("position:relative;");
		css.append("width:fit-content;");
		css.append("padding:8px;");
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

		css.append(".template-grid .template-cell {");
		css.append("display:flex;");
		css.append("align-items:center;");
		css.append("justify-content:center;");
		css.append("position:relative;");
		css.append("z-index:1;");
		css.append("min-width:0;");
		css.append("min-height:0;");
		css.append("padding:1.6px;");
		css.append("border:none;");
		css.append("background-color:transparent;");
		css.append("overflow-wrap:anywhere;");
		css.append("text-align:center;");
		css.append("font-size:50px;");
		css.append("font-weight:normal;");
		css.append("box-sizing:border-box;");
		css.append("overflow:hidden;");
		css.append("}\n");

		css.append(".template-grid .template-grid-row {");
		css.append("position:relative;");
		css.append("grid-column:1;");
		css.append("min-width:0;");
		css.append("min-height:0;");
		css.append("height:100%;");
		css.append("box-sizing:border-box;");
		css.append("}\n");

		css.append(".template-grid .template-grid-row > .template-cell {");
		css.append("min-width:0;");
		css.append("min-height:0;");
		css.append("box-sizing:border-box;");
		css.append("}\n");
	}

	/**
	 * 行ごとの列幅のCSSを追加する。
	 */
	private void appendRowCss(
			StringBuilder css,
			List<TemplateRowEntity> rows,
			List<TemplateColumnEntity> columns,
			Set<String> expandableColumns) {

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

			css.append(".template-grid > .template-grid-row[data-row-number=\"")
					.append(rowNumber)
					.append("\"] {");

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

					String columnKey = rowNumber + ":" + column.getColumnNumber();

					String width = TemplateCssUtil.toGridSize(
							column.getWidth(),
							column.getWidthUnit());

					if (expandableColumns.contains(columnKey)) {

						String unit = TemplateCssUtil.validUnit(
								column.getWidthUnit(),
								"px");

						if ("fr".equalsIgnoreCase(unit)) {
							css.append("minmax(max-content,")
									.append(width)
									.append(")");
						} else {
							css.append("minmax(")
									.append(width)
									.append(",max-content)");
						}

					} else {
						css.append(width);
					}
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
	 * セルごとのスタイルを追加する。
	 */
	private void appendEachCellCss(
			StringBuilder css,
			List<TemplateCellEntity> cells,
			Map<Long, ArticleTemplateCellEntity> articleCellMap,
			boolean articleSpecific) {

		for (TemplateCellEntity cell : cells) {

			css.append(".template-grid .template-cell[data-cell-id=\"")
					.append(cell.getCellId())
					.append("\"] {");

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
			appendCellStroke(css, cell);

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

			if (articleSpecific
					&& "VARIABLE".equals(cell.getCellType())) {

				ArticleTemplateCellEntity articleCell = articleCellMap.get(cell.getCellId());

				if (articleCell != null
						&& articleCell.getVariableValue() != null
						&& !articleCell.getVariableValue().isBlank()) {

					css.append("min-width:max-content;");

					String variableValue = articleCell.getVariableValue();

					if (variableValue.contains("\n") || variableValue.contains("\r")) {
						// 変数値に改行がある場合は改行を反映する。
						css.append("white-space:pre-line;");
					} else {
						// 通常の1行表示は従来どおり。
						css.append("white-space:nowrap;");
					}

					css.append("overflow:visible;");
					css.append("overflow-wrap:normal;");
				}
			}
			css.append("}\n");

			appendCellImageCss(css, cell);
		}
	}

	/**
	 * 記事表示時、変数セルと直後の文字セルを連続して表示する。
	 */
	private void appendArticleAdjacentTextCss(
			StringBuilder css,
			List<TemplateCellEntity> cells,
			Map<Long, ArticleTemplateCellEntity> articleCellMap) {

		for (TemplateCellEntity variableCell : cells) {

			if (!"VARIABLE".equals(variableCell.getCellType())) {
				continue;
			}

			ArticleTemplateCellEntity articleCell = articleCellMap.get(variableCell.getCellId());

			if (articleCell == null
					|| articleCell.getVariableValue() == null
					|| articleCell.getVariableValue().isBlank()) {
				continue;
			}

			int nextColumn = variableCell.getColumnNumber()
					+ (variableCell.getColumnSpan() != null
							? variableCell.getColumnSpan()
							: 1);

			for (TemplateCellEntity nextCell : cells) {

				if (!"TEXT".equals(nextCell.getCellType())
						|| !variableCell.getRowNumber().equals(nextCell.getRowNumber())
						|| nextCell.getColumnNumber() != nextColumn) {
					continue;
				}

				// 変数セルの右余白をなくす
				css.append(".template-grid .template-cell[data-cell-id=\"")
						.append(variableCell.getCellId())
						.append("\"] {");
				css.append("padding-right:0;");
				css.append("}\n");

				// 直後の文字セルの左余白をなくす
				css.append(".template-grid .template-cell[data-cell-id=\"")
						.append(nextCell.getCellId())
						.append("\"] {");
				css.append("padding-left:0;");
				css.append("}\n");

				break;
			}
		}
	}

	/**
	 * セルの配置(grid-row / grid-column)を追加する。
	 */
	private void appendCellPosition(StringBuilder css, TemplateCellEntity cell) {

		boolean merged = cell.getRowSpan() != null
				&& cell.getRowSpan() > 1;

		if (merged) {
			// 行またぎセルの座標は親グリッド上に配置する。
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
	 * セル文字の縁取りをCSSに設定する。
	 */
	private void appendCellStroke(
			StringBuilder css,
			TemplateCellEntity cell) {

		if (cell.getTextStrokeColor() == null
				|| cell.getTextStrokeWidth() == null
				|| cell.getTextStrokeWidth().compareTo(BigDecimal.ZERO) <= 0) {
			return;
		}

		double width = cell.getTextStrokeWidth().doubleValue();

		css.append("text-shadow:");

		for (int i = 0; i < 16; i++) {
			double angle = (2 * Math.PI * i) / 16;
			double offsetX = Math.cos(angle) * width;
			double offsetY = Math.sin(angle) * width;

			if (i > 0) {
				css.append(",");
			}

			css.append(String.format(
					java.util.Locale.ROOT,
					"%.2fpx %.2fpx 0 %s",
					offsetX,
					offsetY,
					cell.getTextStrokeColor()));
		}

		css.append(";");
	}

	/**
	 * セル内画像のサイズを追加する。
	 */
	private void appendCellImageCss(
			StringBuilder css,
			TemplateCellEntity cell) {

		if (cell.getImageWidth() == null
				&& cell.getImageHeight() == null) {
			return;
		}

		css.append(".template-grid .template-cell[data-cell-id=\"")
				.append(cell.getCellId())
				.append("\"] img {");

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

	/**
	 * 記事固有の値によって拡張が必要な列を取得する。
	 */
	private Set<String> getExpandableColumns(
			List<TemplateCellEntity> cells,
			Map<Long, ArticleTemplateCellEntity> articleCellMap) {

		Set<String> result = new HashSet<>();

		for (TemplateCellEntity cell : cells) {

			if (!"VARIABLE".equals(cell.getCellType())) {
				continue;
			}

			ArticleTemplateCellEntity articleCell = articleCellMap.get(cell.getCellId());

			if (articleCell == null
					|| articleCell.getVariableValue() == null
					|| articleCell.getVariableValue().isBlank()) {
				continue;
			}

			int start = cell.getColumnNumber();
			int span = cell.getColumnSpan() != null
					? cell.getColumnSpan()
					: 1;

			for (int i = 0; i < span; i++) {
				result.add(
						cell.getRowNumber() + ":" + (start + i));
			}
		}

		return result;
	}
}
