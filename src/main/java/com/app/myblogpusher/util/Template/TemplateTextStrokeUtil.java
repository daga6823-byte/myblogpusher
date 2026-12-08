/**
 * セルの文字の縁取りCSSの生成を担当するユーティリティ
 *
 * 文字本体を侵食しないよう、複数方向のtext-shadowで縁取りを描画する。
 */
package com.app.myblogpusher.util.Template;

import java.math.BigDecimal;
import java.math.RoundingMode;

import com.app.myblogpusher.entity.Template.TemplateCellEntity;

public final class TemplateTextStrokeUtil {

	/** 縁取りの太さの上限(px) */
	private static final BigDecimal MAX_STROKE_WIDTH = new BigDecimal("3.0");

	/** 縁取りを描画する方向の数 */
	private static final int DIRECTIONS = 16;

	private TemplateTextStrokeUtil() {
	}

	/**
	 * 文字本体を侵食しないよう、複数方向のtext-shadowで縁取りを描画する。
	 *
	 * 太さが0以下または上限超過の場合、色が空または使用できない文字を含む場合は追加しない。
	 */
	public static void appendTextStrokeShadow(
			StringBuilder css,
			TemplateCellEntity cell) {

		BigDecimal width = cell.getTextStrokeWidth();
		String color = cell.getTextStrokeColor();

		if (width == null
				|| width.compareTo(BigDecimal.ZERO) <= 0
				|| width.compareTo(MAX_STROKE_WIDTH) > 0
				|| color == null
				|| color.isBlank()) {
			return;
		}

		String safeColor = color.trim();

		if (!TemplateCssUtil.isSafeCssValue(safeColor)) {
			return;
		}

		BigDecimal radius = width.stripTrailingZeros();

		StringBuilder shadow = new StringBuilder();

		for (int i = 0; i < DIRECTIONS; i++) {

			double angle = (2.0 * Math.PI * i) / DIRECTIONS;

			BigDecimal offsetX = BigDecimal.valueOf(Math.cos(angle))
					.multiply(radius)
					.setScale(2, RoundingMode.HALF_UP);

			BigDecimal offsetY = BigDecimal.valueOf(Math.sin(angle))
					.multiply(radius)
					.setScale(2, RoundingMode.HALF_UP);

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