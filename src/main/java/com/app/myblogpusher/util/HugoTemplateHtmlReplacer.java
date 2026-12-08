/**
 * 記事本文内の旧編集用テンプレートHTMLの置換を担当するユーティリティ
 *
 * class に template-grid を含む div を探し、
 * 対応する閉じタグまでを投稿用HTMLに置き換える。
 */
package com.app.myblogpusher.util;

import java.util.regex.Matcher;
import java.util.regex.Pattern;

public final class HugoTemplateHtmlReplacer {

	private HugoTemplateHtmlReplacer() {
	}

	/**
	 * 記事本文内の旧編集用テンプレートHTMLを投稿用HTMLに置き換える。
	 */
	public static String replace(
			String content,
			String templateHtml) {

		if (content == null || content.isBlank()) {
			throw new IllegalStateException("記事本文が空です。");
		}

		Pattern openingPattern = Pattern.compile(
				"<div\\b[^>]*>",
				Pattern.CASE_INSENSITIVE);

		Matcher openingMatcher = openingPattern.matcher(content);

		int templateStart = -1;

		while (openingMatcher.find()) {

			String tag = openingMatcher.group();

			Matcher classMatcher = Pattern.compile(
					"\\bclass\\s*=\\s*(['\"])(.*?)\\1",
					Pattern.CASE_INSENSITIVE).matcher(tag);

			if (!classMatcher.find()) {
				continue;
			}

			String className = classMatcher.group(2);

			if (className.contains("template-grid")
					&& !className.contains("mbp-template")) {
				templateStart = openingMatcher.start();
				break;
			}
		}

		if (templateStart < 0) {
			throw new IllegalStateException(
					"記事本文に旧テンプレートHTMLが見つかりません。");
		}

		Pattern divPattern = Pattern.compile(
				"<div\\b[^>]*>|</div\\s*>",
				Pattern.CASE_INSENSITIVE);

		Matcher divMatcher = divPattern.matcher(content);

		divMatcher.region(templateStart, content.length());

		int depth = 0;
		int templateEnd = -1;

		while (divMatcher.find()) {

			String tag = divMatcher.group();

			if (tag.matches("(?is)</div\\s*>")) {
				depth--;

				if (depth == 0) {
					templateEnd = divMatcher.end();
					break;
				}
			} else {
				depth++;
			}
		}

		if (templateEnd < 0) {
			throw new IllegalStateException(
					"旧テンプレートHTMLの終了位置を特定できません。");
		}

		return content.substring(0, templateStart)
				+ templateHtml
				+ content.substring(templateEnd);
	}
}