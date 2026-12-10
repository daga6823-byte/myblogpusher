/**
 * 記事テンプレートの描画に必要な設定取得を担当する。
 *
 * 下書きまたは公開記事から背景画像URL、セル設定、背景色を取得する。
 */
package com.app.myblogpusher.service.Hugo;

import java.util.List;
import java.util.Optional;

import org.springframework.stereotype.Service;

import com.app.myblogpusher.entity.Article.ArticleEntity;
import com.app.myblogpusher.entity.Article.ArticleTemplateCellEntity;
import com.app.myblogpusher.entity.Article.ArticleTemplateEntity;
import com.app.myblogpusher.service.Article.ArticleTemplateCellService;
import com.app.myblogpusher.service.Article.ArticleTemplateService;
import com.app.myblogpusher.service.Image.ImageAssetQueryService;

import lombok.RequiredArgsConstructor;

@Service
@RequiredArgsConstructor
public class HugoTemplateRenderContextService {

	private final ArticleTemplateCellService articleTemplateCellService;
	private final ArticleTemplateService articleTemplateService;
	private final ImageAssetQueryService imageAssetQueryService;

	public record RenderContext(
			String backgroundImageUrl,
			List<ArticleTemplateCellEntity> cells,
			String backgroundColor) {

		public RenderContext {
			cells = List.copyOf(cells);
		}
	}

	/**
	 * 下書きまたは公開記事からテンプレート描画に必要な情報を取得する。
	 */
	public RenderContext load(
			ArticleEntity article,
			Long workId) {

		List<ArticleTemplateCellEntity> cells;

		if (workId != null) {
			cells = articleTemplateCellService.findByWorkId(
					article.getUserId(),
					workId);
		} else if (article.getArticleId() != null) {
			cells = articleTemplateCellService.findByArticleId(
					article.getUserId(),
					article.getArticleId());
		} else {
			cells = List.of();
		}

		Optional<ArticleTemplateEntity> templateSettings;

		if (workId != null) {
			templateSettings = articleTemplateService.findByWorkId(
					article.getUserId(),
					workId);
		} else if (article.getArticleId() != null) {
			templateSettings = articleTemplateService.findByArticleId(
					article.getUserId(),
					article.getArticleId());
		} else {
			templateSettings = Optional.empty();
		}

		String backgroundImageUrl = null;
		Long backgroundImageAssetId = article.getTemplateBackgroundImageAssetId();

		if (backgroundImageAssetId != null) {
			backgroundImageUrl = imageAssetQueryService.getImageUrl(
					article.getUserId(),
					backgroundImageAssetId);
		}

		String backgroundColor = templateSettings
				.map(ArticleTemplateEntity::getBackgroundColor)
				.orElse(null);

		return new RenderContext(
				backgroundImageUrl,
				cells,
				backgroundColor);
	}
}