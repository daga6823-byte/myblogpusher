/**
 * Hugo記事のFront Matter更新を担当するユーティリティ
 *
 * TOML形式のFront Matterに、テンプレートCSSの参照先(templateCss)を設定する。
 */
package com.app.myblogpusher.util;

public final class HugoFrontMatterUtil {

	private HugoFrontMatterUtil() {
	}

	/**
	 * テンプレートCSSの参照先をFront Matterへ設定する
	 */

	public static String appendTemplateCss(String content, String cssPath) {

		if (content == null || content.isBlank()) {
			throw new IllegalArgumentException("記事本文がありません。");
		}

		if (cssPath == null || cssPath.isBlank()) {
			throw new IllegalArgumentException("CSSパスが指定されていません。");
		}

		String normalizedCssPath = cssPath.replace('\\', '/');

		// static/css/ からの相対パスをURLに変換する。
		if (normalizedCssPath.startsWith("static/")) {
			normalizedCssPath = normalizedCssPath.substring("static".length());
		} else if (!normalizedCssPath.startsWith("/")) {
			normalizedCssPath = "/" + normalizedCssPath;
		}

		if (!normalizedCssPath.startsWith("/css/")) {
			throw new IllegalArgumentException(
					"記事専用CSSのパスが不正です: " + cssPath);
		}

		String cssLine = "templateCss = \"" + normalizedCssPath + "\"";

		// TOML Front Matterの開始位置を確認する。
		if (!content.startsWith("+++\n")
				&& !content.startsWith("+++\r\n")) {
			throw new IllegalArgumentException(
					"TOML Front Matterが見つかりません。");
		}

		int closingIndex = content.indexOf("\n+++", 4);

		if (closingIndex < 0) {
			throw new IllegalArgumentException(
					"TOML Front Matterの終了位置が見つかりません。");
		}

		String frontMatter = content.substring(0, closingIndex);
		String body = content.substring(closingIndex);

		// 既存のtemplateCss設定を除去する。
		frontMatter = frontMatter.replaceAll(
				"(?m)^templateCss\\s*=\\s*.*(?:\\r?\\n|$)", "");

		// Front Matter末尾へ新しい設定を追加する。
		frontMatter = frontMatter.stripTrailing()
				+ "\n"
				+ cssLine;

		return frontMatter + body;
	}
}