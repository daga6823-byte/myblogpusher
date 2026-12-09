/**
 * HTML出力用のエスケープ処理を担当するユーティリティ
 *
 * 特殊文字のエスケープと、改行コードのHTML改行要素への変換を行う。
 */
package com.app.myblogpusher.util.Template;

public final class TemplateHtmlEscapeUtil {

	private TemplateHtmlEscapeUtil() {
	}

	/**
	 * HTML出力用に文字列をエスケープする。
	 */
	public static String escapeHtml(String value) {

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
	public static String escapeHtmlWithLineBreaks(String value) {

		if (value == null) {
			return "";
		}

		return escapeHtml(value)
		        .replace("\\r\\n", "<br>")
		        .replace("\\n", "<br>")
		        .replace("\\r", "<br>")
		        .replace("\r\n", "<br>")
		        .replace("\n", "<br>")
		        .replace("\r", "<br>");
	}
}