
/**
 * 記事の投稿前確認画面に必要なデータの生成を担当するサービス
 *
 * 投稿確認フォームの組み立て、スラッグの決定、
 * サムネイルおよびリポジトリ情報の設定を担当する。
 * 記事の保存やGitHubへの投稿処理は担当しない。
 */
package com.app.myblogpusher.service.Publish;

import java.util.List;
import java.util.Map;

import org.springframework.stereotype.Service;

import com.app.myblogpusher.dto.SlugAnalysisDto;
import com.app.myblogpusher.dto.Publish.PublishPreviewForm;
import com.app.myblogpusher.entity.UserRepositoryEntity;
import com.app.myblogpusher.entity.Article.ArticleEntity;
import com.app.myblogpusher.entity.Article.ArticleTemplateCellEntity;
import com.app.myblogpusher.entity.Article.ArticleTemplateEntity;
import com.app.myblogpusher.entity.Article.ArticleWorkEntity;
import com.app.myblogpusher.service.Facade.TemplateLayoutFacadeService;
import com.app.myblogpusher.service.Image.ImageAssetQueryService;
import com.app.myblogpusher.service.Template.TemplateRenderService;
import com.app.myblogpusher.util.SlugUtil;
import com.vladsch.flexmark.html.HtmlRenderer;
import com.vladsch.flexmark.parser.Parser;

@Service
public class PublishPreviewService {

	private final SlugUtil slugUtil;
	private final TemplateRenderService templateRenderService;
	private final ImageAssetQueryService imageAssetQueryService;

	/**
	 * スラッグ解析・生成に使用するサービスを受け取る。
	 */
	public PublishPreviewService(SlugUtil slugUtil,
			TemplateRenderService templateRenderService,
			TemplateLayoutFacadeService templateLayoutFacadeService,
			ImageAssetQueryService imageAssetQueryService) {

		this.slugUtil = slugUtil;
		this.templateRenderService = templateRenderService;
		this.imageAssetQueryService = imageAssetQueryService;
	}

	/**
	 * 投稿前確認画面に表示するフォームとスラッグ解析結果を生成する。
	 *
	 * スラッグは既存値を優先し、未設定の場合に限り新規生成する。
	 * サムネイルは保存済みワークを優先し、なければ投稿済み記事から引き継ぐ。
	 *
	 * @param workId 保存済みワークID
	 * @param title 記事タイトル
	 * @param content 記事本文
	 * @param categoryId 選択されたカテゴリーグループID
	 * @param work 保存済みワーク
	 * @param existingArticle 対応する投稿済み記事
	 * @param repo 投稿先リポジトリ情報
	 * @param primarySlug 最優先で使用する既存スラッグ
	 * @param fallbackSlug 最優先のスラッグがない場合に使用する既存スラッグ
	 * @return 投稿確認フォームとスラッグ解析結果
	 */
	public PublishPreviewData createPreviewData(
			Long workId,
			String title,
			String content,
			Long categoryId,
			ArticleWorkEntity work,
			ArticleEntity existingArticle,
			UserRepositoryEntity repo,
			String primarySlug,
			String fallbackSlug,
			ArticleTemplateEntity articleTemplate,
			List<ArticleTemplateCellEntity> articleTemplateCells) {

		// タイトルからスラッグ候補の解析結果を生成する。
		List<SlugAnalysisDto> analysis = slugUtil.analyzeSlug(title);

		// 投稿済み記事は既存スラッグを維持する。
		// 新規記事・下書きは現在のタイトルと辞書からスラッグを生成する。
		String slug;

		if (existingArticle != null && primarySlug != null && !primarySlug.isBlank()) {
			slug = primarySlug;
		} else if (existingArticle != null && fallbackSlug != null && !fallbackSlug.isBlank()) {
			slug = fallbackSlug;
		} else {
			// 形態素解析結果から辞典変換済みのスラッグを生成する。
			slug = slugUtil.generateSlugFromAnalysis(analysis);
		}

		// 投稿確認画面に渡す基本情報を設定する。
		PublishPreviewForm form = new PublishPreviewForm();
		form.setArticleId(workId);
		form.setArticleTitle(title);
		// 投稿用Markdown本文は加工せず、そのまま保持する
		form.setArticleContent(content);

		// テンプレート未設定なら従来のMarkdownプレビューを使用する。
		if (articleTemplate == null
				|| articleTemplate.getTemplateId() == null) {

			// テンプレートが選択されている場合は、テンプレートHTML・CSSを生成する。
			if (articleTemplate != null) {

				Long userId = work.getUserId();
				Long templateId = articleTemplate.getTemplateId();

				// 記事ごとの背景画像URLを取得する。
				String backgroundImageUrl = null;

				Long backgroundImageAssetId = articleTemplate.getBackgroundImageAssetId();

				if (backgroundImageAssetId != null) {
					backgroundImageUrl = imageAssetQueryService.getImageUrl(
							userId,
							backgroundImageAssetId);
				}

				// 記事固有のセル設定を反映してテンプレートを生成する。
				Map<String, String> templateData = templateRenderService.generate(
						userId,
						templateId,
						backgroundImageUrl,
						articleTemplateCells);

				String previewHtml = templateData.get("html");
				String previewCss = templateData.get("css");

				// 記事側で背景色が指定されている場合は上書きする。
				String backgroundColor = articleTemplate.getBackgroundColor();

				if (backgroundColor != null && !backgroundColor.isBlank()) {
					previewCss += "\n.mbp-template-" + templateId
							+ " { background-color: " + backgroundColor + "; }\n";
				}

				form.setPreviewHtml(previewHtml);
				form.setPreviewCss(previewCss);

			} else {

				// テンプレート未選択時は従来のMarkdown表示を維持する。
				form.setPreviewHtml(convertToPreviewHtml(content));
				form.setPreviewCss(null);
			}
			form.setPreviewCss(null);

		} else {
			Long templateId = articleTemplate.getTemplateId();

			String backgroundImageUrl = null;
			if (articleTemplate.getBackgroundImageAssetId() != null) {
				backgroundImageUrl = imageAssetQueryService.getImageUrl(
						work.getUserId(),
						articleTemplate.getBackgroundImageAssetId());
			}

			Map<String, String> templateData = templateRenderService.generate(
					work.getUserId(),
					templateId,
					backgroundImageUrl,
					articleTemplateCells);

			String previewCss = templateData.get("css");

			if (articleTemplate.getBackgroundColor() != null
					&& !articleTemplate.getBackgroundColor().isBlank()) {
				previewCss += "\n.mbp-template-" + templateId + " {"
						+ "background-color:" + articleTemplate.getBackgroundColor() + ";}";
			}

			form.setPreviewHtml(templateData.get("html"));
			form.setPreviewCss(previewCss);
		}
		form.setCategoryId(categoryId);
		form.setSlug(slug);

		// 保存済みワークのサムネイルを最初に取得する。
		String thumbnailUrl = work != null
				? work.getThumbnailUrl()
				: null;

		// ワークにサムネイルがなければ、投稿済み記事の値を引き継ぐ。
		if ((thumbnailUrl == null || thumbnailUrl.isBlank())
				&& existingArticle != null) {
			thumbnailUrl = existingArticle.getThumbnailUrl();
		}

		// サムネイルと投稿先リポジトリの情報をフォームに設定する。
		form.setThumbnailUrl(thumbnailUrl);
		form.setRepoOwner(repo.getRepoOwner());
		form.setRepoName(repo.getRepoName());

		// コントローラーが画面表示に必要なデータをまとめて返す。
		return new PublishPreviewData(form, analysis);
	}

	/**
	 * 投稿確認画面のフォームとスラッグ解析結果をまとめて保持するデータクラス
	 */
	public static class PublishPreviewData {

		private final PublishPreviewForm form;
		private final List<SlugAnalysisDto> analysis;

		/**
		 * 画面表示に必要なフォームと解析結果を保持する。
		 */
		public PublishPreviewData(
				PublishPreviewForm form,
				List<SlugAnalysisDto> analysis) {
			this.form = form;
			this.analysis = analysis;
		}

		/** 投稿確認フォームを返す。 */
		public PublishPreviewForm getForm() {
			return form;
		}

		/** スラッグ解析結果を返す。 */
		public List<SlugAnalysisDto> getAnalysis() {
			return analysis;
		}
	}

	/**
	 * 投稿前確認画面用にMarkdown本文をHTMLへ変換する
	 *
	 * 投稿用の本文データには変更を加えない。
	 */
	private String convertToPreviewHtml(String content) {

		if (content == null || content.isBlank()) {
			return "";
		}

		// Hugo Front Matterをプレビュー対象から除外する
		String body = content.replaceFirst(
				"\\A\\+\\+\\+\\s*\\R[\\s\\S]*?\\R\\+\\+\\+\\s*(?:\\R|$)",
				"");

		Parser parser = Parser.builder().build();
		HtmlRenderer renderer = HtmlRenderer.builder().build();

		String renderedHtml = renderer.render(parser.parse(body));

		return org.jsoup.Jsoup.clean(
				renderedHtml,
				org.jsoup.safety.Safelist.relaxed());
	}
}
