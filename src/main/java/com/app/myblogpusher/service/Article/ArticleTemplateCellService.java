
/**
 * 記事ごとのテンプレートセル情報を管理するサービス
 *
 * 編集中の記事のセル情報の取得・保存と、
 * 公開時にArticleWorkからArticleへの引き継ぎを担当する。
 *
 * セルの配置や装飾などのマスター情報は変更しない。
 * セル情報はユーザー単位で管理する。
 */
package com.app.myblogpusher.service.Article;

import java.time.LocalDateTime;
import java.util.List;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.app.myblogpusher.entity.Article.ArticleTemplateCellEntity;
import com.app.myblogpusher.repository.Article.ArticleTemplateCellRepository;

import lombok.RequiredArgsConstructor;

@Service
@RequiredArgsConstructor
public class ArticleTemplateCellService {

	private final ArticleTemplateCellRepository articleTemplateCellRepository;

	private final ArticleWorkService articleWorkService;

	/**
	 * 編集中の記事のセル情報を取得する
	 */
	@Transactional(readOnly = true)
	public List<ArticleTemplateCellEntity> findByWorkId(
			Long userId,
			Long workId) {

		return articleTemplateCellRepository
				.findByUserIdAndWorkIdOrderByIdAsc(userId, workId);
	}

	/**
	 * 編集中の記事のセル情報を置き換えて保存する
	 *
	 * VARIABLE値・IMAGE割り当て・背景画像IDを保存する。
	 */
	@Transactional
	public void saveWorkCells(Long userId, Long workId, Long templateId,
			List<ArticleTemplateCellEntity> cells) {
		validateSaveParameters(userId, templateId, cells);
		articleWorkService.findById(workId, userId);

		LocalDateTime now = LocalDateTime.now();

		List<ArticleTemplateCellEntity> saveCells = new java.util.ArrayList<>();

		for (ArticleTemplateCellEntity source : cells) {

			ArticleTemplateCellEntity entity = articleTemplateCellRepository
					.findByUserIdAndWorkIdAndCellId(
							userId, workId, source.getCellId())
					.orElseGet(ArticleTemplateCellEntity::new);

			boolean isNew = entity.getId() == null;

			entity.setUserId(userId);
			entity.setWorkId(workId);
			entity.setArticleId(null);
			entity.setTemplateId(templateId);
			entity.setCellId(source.getCellId());

			// 記事固有の設定値を上書きする。
			// nullも反映し、セル種類変更時に古い設定を残さない。
			entity.setVariableValue(source.getVariableValue());
			entity.setImageAssetId(source.getImageAssetId());

			if (isNew) {
				entity.setCreateDate(now);
			}

			entity.setUpdateDate(now);

			saveCells.add(entity);
		}

		if (!saveCells.isEmpty()) {
			articleTemplateCellRepository.saveAll(saveCells);
		}
	}

	/**
	 * 公開済み記事のセル情報を取得する
	 */
	@Transactional(readOnly = true)
	public List<ArticleTemplateCellEntity> findByArticleId(
			Long userId,
			Long articleId) {

		return articleTemplateCellRepository
				.findByUserIdAndArticleIdOrderByIdAsc(userId, articleId);
	}

	/**
	 * 公開済み記事のセル情報を置き換えて保存する
	 *
	 * VARIABLE値・IMAGE割り当て・背景画像IDを保存する。
	 */
	@Transactional
	public void saveArticleCells(Long userId, Long articleId, Long templateId,
			List<ArticleTemplateCellEntity> cells) {
		validateSaveParameters(userId, templateId, cells);

		if (articleId == null) {
			throw new IllegalArgumentException("記事IDは必須です。");
		}

		LocalDateTime now = LocalDateTime.now();

		List<ArticleTemplateCellEntity> saveCells = new java.util.ArrayList<>();

		for (ArticleTemplateCellEntity source : cells) {

			ArticleTemplateCellEntity entity = articleTemplateCellRepository
					.findByUserIdAndArticleIdAndCellId(
							userId, articleId, source.getCellId())
					.orElseGet(ArticleTemplateCellEntity::new);

			boolean isNew = entity.getId() == null;

			entity.setUserId(userId);
			entity.setWorkId(null);
			entity.setArticleId(articleId);
			entity.setTemplateId(templateId);
			entity.setCellId(source.getCellId());

			entity.setVariableValue(source.getVariableValue());
			entity.setImageAssetId(source.getImageAssetId());

			if (isNew) {
				entity.setCreateDate(now);
			}

			entity.setUpdateDate(now);

			saveCells.add(entity);
		}

		if (!saveCells.isEmpty()) {
			articleTemplateCellRepository.saveAll(saveCells);
		}
	}

	/**
	 * 保存パラメーターを検証する
	 */
	private void validateSaveParameters(
			Long userId,
			Long templateId,
			List<ArticleTemplateCellEntity> cells) {

		if (userId == null) {
			throw new IllegalArgumentException("ユーザーIDは必須です。");
		}

		if (templateId == null) {
			throw new IllegalArgumentException("テンプレートIDは必須です。");
		}

		if (cells == null) {
			throw new IllegalArgumentException("セル情報が指定されていません。");
		}

		for (ArticleTemplateCellEntity cell : cells) {

			if (cell == null) {
				throw new IllegalArgumentException(
						"セル情報にnullが含まれています。");
			}

			if (cell.getCellId() == null) {
				throw new IllegalArgumentException(
						"セルIDが指定されていません。");
			}
		}
	}

	/**
	 * 保存するセル情報に所有者・記事・テンプレート情報を設定する
	 */
	private void prepareCell(ArticleTemplateCellEntity cell, Long userId, Long workId, Long articleId,
			Long templateId, LocalDateTime now) {
		cell.setId(null);
		cell.setUserId(userId);
		cell.setWorkId(workId);
		cell.setArticleId(articleId);
		cell.setTemplateId(templateId);
		cell.setCreateDate(now);
		cell.setUpdateDate(now);
	}

	/**
	 * 公開時に編集用セル情報を記事側へ引き継ぐ
	 *
	 * 記事側に同じセルIDが存在する場合は既存レコードを更新し、
	 * 存在しない場合は記事側に新規作成する。
	 *
	 * 引き継ぎ完了後、work側のセル情報を削除する。
	 */
	@Transactional
	public void transferWorkCellsToArticle(
			Long userId,
			Long workId,
			Long articleId) {

		if (userId == null || workId == null || articleId == null) {
			throw new IllegalArgumentException(
					"ユーザーID・作業ID・記事IDは必須です。");
		}

		List<ArticleTemplateCellEntity> workCells = articleTemplateCellRepository
				.findByUserIdAndWorkIdOrderByIdAsc(userId, workId);

		LocalDateTime now = LocalDateTime.now();

		List<ArticleTemplateCellEntity> articleCells = new java.util.ArrayList<>();

		for (ArticleTemplateCellEntity workCell : workCells) {

			// 記事側に同じセルIDがあれば既存レコードを取得する。
			ArticleTemplateCellEntity articleCell = articleTemplateCellRepository
					.findByUserIdAndArticleIdAndCellId(
							userId,
							articleId,
							workCell.getCellId())
					.orElseGet(ArticleTemplateCellEntity::new);

			boolean isNew = articleCell.getId() == null;

			articleCell.setUserId(userId);
			articleCell.setWorkId(null);
			articleCell.setArticleId(articleId);
			articleCell.setTemplateId(workCell.getTemplateId());
			articleCell.setCellId(workCell.getCellId());

			// work側の最新設定を反映する。
			articleCell.setVariableValue(workCell.getVariableValue());
			articleCell.setImageAssetId(workCell.getImageAssetId());

			if (isNew) {
				articleCell.setCreateDate(
						workCell.getCreateDate() != null
								? workCell.getCreateDate()
								: now);
			}

			articleCell.setUpdateDate(now);

			articleCells.add(articleCell);
		}

		// work側のレコードを整理する。
		articleTemplateCellRepository
				.deleteByUserIdAndWorkId(userId, workId);

		// 記事側の既存レコードを更新し、新しいセルは追加する。
		if (!articleCells.isEmpty()) {
			articleTemplateCellRepository.saveAll(articleCells);
		}
	}

	/**
	 * 編集中の記事のセル情報を削除する
	 */
	@Transactional
	public void deleteWorkCells(Long userId, Long workId) {
		articleTemplateCellRepository
				.deleteByUserIdAndWorkId(userId, workId);
	}
}
