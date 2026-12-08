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
	public static String appendTemplateCss(
			String content,
			String cssFileName) {

		if (content == null || content.isBlank()) {
			throw new IllegalStateException(
					"記事本文が空のためFront Matterを更新できません。");
		}

		String cssPath = "/css/templates/" + cssFileName;

		// TOML形式のFront Matterを取得
		if (!content.startsWith("+++\n")) {
			throw new IllegalStateException(
					"TOML形式のFront Matterが見つかりません。");
		}

		int endIndex = content.indexOf("\n+++", 4);

		if (endIndex == -1) {
			throw new IllegalStateException(
					"Front Matterの終了位置が見つかりません。");
		}

		String frontMatterBody = content.substring(4, endIndex);

		// 既存のtemplateCssを削除
		frontMatterBody = frontMatterBody.replaceAll(
				"(?m)^templateCss\\s*=.*(?:\\R|$)",
				"");

		frontMatterBody = frontMatterBody.stripTrailing();

		// CSS参照先を追加
		String updatedFrontMatter = "+++\n"
				+ frontMatterBody
				+ "\ntemplateCss = \""
				+ cssPath
				+ "\"\n"
				+ "+++";

		return updatedFrontMatter
				+ content.substring(endIndex + 4);
	}
}