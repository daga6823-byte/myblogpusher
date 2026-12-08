/**
 * テンプレートのHTML・CSS生成を担当するサービス
 *
 * DBに保存されたテンプレート、行、列、セルの情報から
 * テンプレート専用のHTMLとCSSを生成する。
 *
 * 画像URLは既存のImageAssetQueryServiceから取得する。
 */
package com.app.myblogpusher.service.Template;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;
import java.util.stream.Collectors;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.app.myblogpusher.entity.Article.ArticleTemplateCellEntity;
import com.app.myblogpusher.entity.Template.TemplateCellEntity;
import com.app.myblogpusher.entity.Template.TemplateColumnEntity;
import com.app.myblogpusher.entity.Template.TemplateEntity;
import com.app.myblogpusher.entity.Template.TemplateRowEntity;
import com.app.myblogpusher.service.Facade.TemplateLayoutFacadeService;
import com.app.myblogpusher.service.Image.ImageAssetQueryService;

import lombok.RequiredArgsConstructor;

@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class TemplateRenderService {

	private final TemplateService templateService;
	private final TemplateLayoutFacadeService templateLayoutFacadeService;
	private final ImageAssetQueryService imageAssetQueryService;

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

		TemplateEntity template = templateService.getTemplate(userId, templateId);

		List<TemplateRowEntity> rows = templateLayoutFacadeService.getRows(templateId);
		List<TemplateColumnEntity> columns = templateLayoutFacadeService.getColumns(templateId);
		List<TemplateCellEntity> cells = templateLayoutFacadeService.getCells(templateId);

		Map<Long, ArticleTemplateCellEntity> articleCellMap = new HashMap<>();

		if (articleCells != null) {
			for (ArticleTemplateCellEntity articleCell : articleCells) {
				articleCellMap.put(articleCell.getCellId(), articleCell);
			}
		}

		String cssClass = "mbp-template-" + templateId;
		String cssFileName = generateCssFileName(template);

		String html = generateHtml(
				rows,
				cells,
				cssClass,
				backgroundImageUrl,
				articleCellMap,
				userId);

		String css = generateCss(
				template,
				rows,
				columns,
				cells,
				cssClass);

		Map<String, String> result = new HashMap<>();
		result.put("html", html);
		result.put("css", css);
		result.put("cssFileName", cssFileName);

		return result;
	}

	/**
	 * テンプレート識別キーとIDからCSSファイル名を生成する。
	 */
	private String generateCssFileName(TemplateEntity template) {

		String safeKey = template.getTemplateKey()
				.toLowerCase()
				.replaceAll("[^a-z0-9_-]", "-")
				.replaceAll("-+", "-")
				.replaceAll("^-|-$", "");

		if (safeKey.isBlank()) {
			safeKey = "template";
		}

		return safeKey + "-" + template.getTemplateId() + ".css";
	}

	/**
	 * テンプレート全体とセルのHTMLを生成する。
	 *
	 * 通常セルは行ごとのグリッドに配置する。
	 * 行またぎ結合セルは親グリッド上に配置する。
	 */
	private String generateHtml(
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
					.append(escapeHtml(backgroundImageUrl))
					.append("&quot;);\"");
		}

		html.append(">");

		// 通常セルを行ごとのグリッドに配置する。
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

		// 行またぎ結合セルを親グリッドに配置する。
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

		html.append("</div>");

		return html.toString();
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

			html.append(escapeHtmlWithLineBreaks(cell.getCellContent()));

		} else if ("VARIABLE".equals(cellType)) {

			if (articleCell != null) {
				html.append(escapeHtmlWithLineBreaks(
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
						.append(escapeHtml(imageUrl))
						.append("\" alt=\"\">");
			}

			html.append("</div>");
		}
	}

	/**
	 * テンプレート専用CSSを生成する。
	 */
	private String generateCss(
			TemplateEntity template,
			List<TemplateRowEntity> rows,
			List<TemplateColumnEntity> columns,
			List<TemplateCellEntity> cells,
			String cssClass) {

		StringBuilder css = new StringBuilder();

		// テンプレート全体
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

		appendCssProperty(
				css,
				"background-color",
				template.getBackgroundColor());

		css.append("}\n");

		// 行ごとの列幅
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

					css.append(toGridSize(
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

		// セルごとのスタイル
		for (TemplateCellEntity cell : cells) {

			css.append(".").append(cssClass)
					.append(" .mbp-cell-")
					.append(cell.getCellId())
					.append(" {");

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

			appendCssProperty(
					css,
					"background-color",
					cell.getBackgroundColor());

			appendCssProperty(
					css,
					"color",
					cell.getTextColor());

			appendCssProperty(
					css,
					"font-weight",
					cell.getFontWeight());

			String cellTextAlign = cell.getTextAlign();
			String cellVerticalAlign = cell.getVerticalAlign();

			if (cellTextAlign != null || cellVerticalAlign != null) {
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

			appendTextStrokeShadow(css, cell);

			if (cell.getFontSize() != null) {
				css.append("font-size:")
						.append(cell.getFontSize().toPlainString())
						.append("px;");
			}

			if (cell.getPadding() != null) {
				css.append("padding:")
						.append(cell.getPadding().toPlainString())
						.append(validUnit(cell.getPaddingUnit(), "px"))
						.append(";");
			}

			css.append("}\n");

			// セル内画像のサイズ
			if (cell.getImageWidth() != null
					|| cell.getImageHeight() != null) {

				css.append(".").append(cssClass)
						.append(" .mbp-cell-")
						.append(cell.getCellId())
						.append(" img {");

				css.append("max-width:100%;");
				css.append("max-height:100%;");
				css.append("object-fit:contain;");

				appendPixelSize(css, "width", cell.getImageWidth());
				appendPixelSize(css, "height", cell.getImageHeight());

				css.append("}\n");
			}
		}

		return css.toString();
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

			sizes.append(toGridSize(
					row.getHeight(),
					row.getHeightUnit()));
		}

		return sizes.toString();
	}

	/**
	 * 数値と単位からGridサイズを生成する。
	 */
	private String toGridSize(BigDecimal value, String unit) {

		if (value == null) {
			return "auto";
		}

		return value.toPlainString() + validUnit(unit, "px");
	}

	/**
	 * CSSの数値サイズを追加する。
	 */
	private void appendPixelSize(
			StringBuilder css,
			String property,
			BigDecimal value) {

		if (value != null) {
			css.append(property)
					.append(":")
					.append(value.toPlainString())
					.append("px;");
		}
	}

	/**
	 * CSSプロパティを追加する。
	 */
	private void appendCssProperty(
			StringBuilder css,
			String property,
			String value) {

		if (value == null || value.isBlank()) {
			return;
		}

		String safeValue = value.trim();

		if (safeValue.matches("[a-zA-Z0-9#(),.%\\s-]+")) {
			css.append(property)
					.append(":")
					.append(safeValue)
					.append(";");
		}
	}

	/**
	 * CSSの単位を検証する。
	 */
	private String validUnit(String unit, String defaultUnit) {

		if (unit == null || unit.isBlank()) {
			return defaultUnit;
		}

		return switch (unit.toLowerCase()) {
		case "px", "%", "rem", "em", "vw", "vh", "fr" -> unit;
		default -> defaultUnit;
		};
	}

	/**
	 * HTML出力用に文字列をエスケープする。
	 */
	private String escapeHtml(String value) {

		if (value == null) {
			return "";
		}

		return value
				.replace("&", "&amp;")
				.replace("<", "&lt;")
				.replace(">", "&gt;")
				.replace("\"", "&quot;")
				.replace("'", "&#39;");
	}

	/**
	 * HTML出力用にエスケープし、改行コードをHTMLの改行要素に変換する。
	 */
	private String escapeHtmlWithLineBreaks(String value) {

		if (value == null) {
			return "";
		}

		return escapeHtml(value)
				.replace("\r\n", "<br>")
				.replace("\n", "<br>")
				.replace("\r", "<br>");
	}

	/**
	 * 文字本体を侵食しないよう、複数方向のtext-shadowで縁取りを描画する。
	 */
	private void appendTextStrokeShadow(
			StringBuilder css,
			TemplateCellEntity cell) {

		BigDecimal width = cell.getTextStrokeWidth();
		String color = cell.getTextStrokeColor();

		if (width == null
				|| width.compareTo(BigDecimal.ZERO) <= 0
				|| width.compareTo(new BigDecimal("3.0")) > 0
				|| color == null
				|| color.isBlank()) {
			return;
		}

		String safeColor = color.trim();

		if (!safeColor.matches("[a-zA-Z0-9#(),.%\\s-]+")) {
			return;
		}

		BigDecimal radius = width.stripTrailingZeros();

		int directions = 16;
		StringBuilder shadow = new StringBuilder();

		for (int i = 0; i < directions; i++) {

			double angle = (2.0 * Math.PI * i) / directions;

			BigDecimal offsetX = BigDecimal.valueOf(Math.cos(angle))
					.multiply(radius)
					.setScale(2, java.math.RoundingMode.HALF_UP);

			BigDecimal offsetY = BigDecimal.valueOf(Math.sin(angle))
					.multiply(radius)
					.setScale(2, java.math.RoundingMode.HALF_UP);

			if (shadow.length() > 0) {
				shadow.append(",");
			}

			shadow.append(offsetX.toPlainString())
					.append("px ")
					.append(offsetY.toPlainString())
					.append("px 0 ")
					.append(safeColor);
		}

		css.append("text-shadow:")
				.append(shadow)
				.append(";");
	}
}