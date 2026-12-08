/**
 * テンプレートCSSの生成で使う共通処理をまとめたユーティリティ
 *
 * CSS値の安全性検証とプロパティの追加、Gridサイズへの変換、単位の検証、
 * テンプレートのCSSファイル名生成を担当する。
 */
package com.app.myblogpusher.util.Template;

import java.math.BigDecimal;

import com.app.myblogpusher.entity.Template.TemplateEntity;

public final class TemplateCssUtil {

	private static final String SAFE_CSS_VALUE_PATTERN = "[a-zA-Z0-9#(),.%\\s-]+";

	private TemplateCssUtil() {
	}

	/**
	 * CSS値として使用できる文字だけで構成されているか判定する。
	 */
	public static boolean isSafeCssValue(String value) {
		return value != null && value.matches(SAFE_CSS_VALUE_PATTERN);
	}

	/**
	 * CSSプロパティを追加する。
	 *
	 * 値が空の場合や、使用できない文字を含む場合は追加しない。
	 */
	public static void appendCssProperty(
			StringBuilder css,
			String property,
			String value) {

		if (value == null || value.isBlank()) {
			return;
		}

		String safeValue = value.trim();

		if (isSafeCssValue(safeValue)) {
			css.append(property)
					.append(":")
					.append(safeValue)
					.append(";");
		}
	}

	/**
	 * CSSの数値サイズ(px)を追加する。
	 */
	public static void appendPixelSize(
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
	 * 数値と単位からGridサイズを生成する。
	 */
	public static String toGridSize(BigDecimal value, String unit) {

		if (value == null) {
			return "auto";
		}

		return value.toPlainString() + validUnit(unit, "px");
	}

	/**
	 * CSSの単位を検証する。
	 */
	public static String validUnit(String unit, String defaultUnit) {

		if (unit == null || unit.isBlank()) {
			return defaultUnit;
		}

		return switch (unit.toLowerCase()) {
		case "px", "%", "rem", "em", "vw", "vh", "fr" -> unit;
		default -> defaultUnit;
		};
	}

	/**
	 * テンプレート識別キーとIDからCSSファイル名を生成する。
	 */
	public static String generateCssFileName(TemplateEntity template) {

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
	 * 記事専用のCSSファイル名を生成する。
	 */
	public static String generateArticleCssFileName(
	        TemplateEntity template,
	        Long articleId) {

	    if (articleId == null) {
	        throw new IllegalArgumentException(
	                "記事専用CSSの生成にはarticleIdが必要です。");
	    }

	    return generateCssFileName(template)
	            .replace(".css", "-article-" + articleId + ".css");
	}
}