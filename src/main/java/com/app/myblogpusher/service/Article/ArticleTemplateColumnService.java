/**
 * 記事ごとのテンプレート列幅を管理するサービス
 *
 * 下書き・公開済み記事それぞれの列幅の取得と保存を担当する。
 */
package com.app.myblogpusher.service.Article;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.app.myblogpusher.entity.Article.ArticleTemplateColumnEntity;
import com.app.myblogpusher.repository.Article.ArticleTemplateColumnRepository;

import lombok.RequiredArgsConstructor;

@Service
@RequiredArgsConstructor
public class ArticleTemplateColumnService {

	private final ArticleTemplateColumnRepository repository;

	/**
	 * 下書きの記事専用列幅を取得する。
	 */
	@Transactional(readOnly = true)
	public List<ArticleTemplateColumnEntity> findByWorkId(
			Long userId,
			Long workId,
			Long templateId) {

		return repository
				.findByUserIdAndWorkIdAndTemplateIdOrderByRowNumberAscColumnNumberAsc(
						userId,
						workId,
						templateId);
	}

	/**
	 * 公開済み記事の記事専用列幅を取得する。
	 */
	@Transactional(readOnly = true)
	public List<ArticleTemplateColumnEntity> findByArticleId(
			Long userId,
			Long articleId,
			Long templateId) {

		return repository
				.findByUserIdAndArticleIdAndTemplateIdOrderByRowNumberAscColumnNumberAsc(
						userId,
						articleId,
						templateId);
	}

	/**
	 * 記事専用列幅を保存する。
	 *
	 * workIdとarticleIdのどちらか一方を指定する。
	 * 既存レコードは更新し、新しい列幅は追加する。
	 * リクエストに含まれない既存レコードは削除する。
	 */
	@Transactional
	public void save(
			Long userId,
			Long workId,
			Long articleId,
			Long templateId,
			List<ArticleTemplateColumnEntity> columns) {

		if (userId == null || templateId == null) {
			throw new IllegalArgumentException(
					"ユーザーIDとテンプレートIDは必須です。");
		}

		if ((workId == null) == (articleId == null)) {
			throw new IllegalArgumentException(
					"workIdとarticleIdのどちらか一方を指定してください。");
		}

		List<ArticleTemplateColumnEntity> existingColumns;

		if (workId != null) {
			existingColumns = repository
					.findByUserIdAndWorkIdAndTemplateIdOrderByRowNumberAscColumnNumberAsc(
							userId,
							workId,
							templateId);
		} else {
			existingColumns = repository
					.findByUserIdAndArticleIdAndTemplateIdOrderByRowNumberAscColumnNumberAsc(
							userId,
							articleId,
							templateId);
		}

		if (columns == null) {
			columns = List.of();
		}

		LocalDateTime now = LocalDateTime.now();

		List<ArticleTemplateColumnEntity> saveColumns = new java.util.ArrayList<>();

		List<ArticleTemplateColumnEntity> deleteColumns = new java.util.ArrayList<>(existingColumns);

		for (ArticleTemplateColumnEntity input : columns) {

			if (input == null
					|| input.getRowNumber() == null
					|| input.getRowNumber() < 1
					|| input.getColumnNumber() == null
					|| input.getColumnNumber() < 1
					|| input.getWidth() == null
					|| input.getWidth().compareTo(BigDecimal.ZERO) <= 0
					|| input.getWidthUnit() == null
					|| !List.of("px", "%", "rem", "em", "vw", "vh", "fr")
							.contains(input.getWidthUnit())) {
				throw new IllegalArgumentException(
						"記事専用列幅の情報が不正です。");
			}

			ArticleTemplateColumnEntity target = existingColumns.stream()
					.filter(existing -> existing.getRowNumber().equals(input.getRowNumber())
							&& existing.getColumnNumber().equals(input.getColumnNumber()))
					.findFirst()
					.orElse(null);

			if (target != null) {
				// 既存レコードを更新する。IDと作成日時は維持する。
				target.setWidth(input.getWidth());
				target.setWidthUnit(input.getWidthUnit());
				target.setUpdateDate(now);

				deleteColumns.remove(target);

			} else {
				// 既存レコードがない場合のみ新規登録する。
				input.setId(null);
				input.setUserId(userId);
				input.setWorkId(workId);
				input.setArticleId(articleId);
				input.setTemplateId(templateId);
				input.setCreateDate(now);
				input.setUpdateDate(now);

				saveColumns.add(input);
			}

			if (target != null) {
				saveColumns.add(target);
			}
		}

		// リクエストから消えた列幅だけ削除する。
		if (!deleteColumns.isEmpty()) {
			repository.deleteAll(deleteColumns);
		}

		// 既存レコードはUPDATE、新規レコードだけINSERTされる。
		if (!saveColumns.isEmpty()) {
			repository.saveAll(saveColumns);
		}
	}
}