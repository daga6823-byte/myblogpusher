
package com.app.myblogpusher.service.Article;

import java.time.LocalDateTime;
import java.util.Optional;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.app.myblogpusher.entity.Article.ArticleTemplateCssEntity;
import com.app.myblogpusher.repository.Article.ArticleTemplateCssRepository;

import lombok.RequiredArgsConstructor;

@Service
@RequiredArgsConstructor
public class ArticleTemplateCssService {

    private final ArticleTemplateCssRepository articleTemplateCssRepository;

    /**
     * 公開記事に紐づくCSS管理情報を取得する
     */
    @Transactional(readOnly = true)
    public Optional<ArticleTemplateCssEntity> findByArticleId(
            Long userId,
            Long articleId) {

        return articleTemplateCssRepository
                .findByUserIdAndArticleId(userId, articleId);
    }

    /**
     * 公開記事のCSS管理情報を登録または更新する
     *
     * 同じ記事IDのレコードが存在する場合は上書きする。
     */
    @Transactional
    public ArticleTemplateCssEntity save(
            Long userId,
            Long articleId,
            Long templateId,
            String cssPath) {

        if (userId == null || articleId == null || templateId == null) {
            throw new IllegalArgumentException(
                    "ユーザーID・記事ID・テンプレートIDは必須です。");
        }

        if (cssPath == null || cssPath.isBlank()) {
            throw new IllegalArgumentException(
                    "CSSファイルの保存先は必須です。");
        }

        LocalDateTime now = LocalDateTime.now();

        ArticleTemplateCssEntity entity = articleTemplateCssRepository
                .findByUserIdAndArticleId(userId, articleId)
                .orElseGet(ArticleTemplateCssEntity::new);

        if (entity.getId() == null) {
            entity.setUserId(userId);
            entity.setArticleId(articleId);
            entity.setCreateDate(now);
        }

        entity.setTemplateId(templateId);
        entity.setCssPath(cssPath);
        entity.setUpdateDate(now);

        return articleTemplateCssRepository.save(entity);
    }

    /**
     * 公開記事のCSS管理情報を削除する
     */
    @Transactional
    public void deleteByArticleId(
            Long userId,
            Long articleId) {

        if (userId == null || articleId == null) {
            throw new IllegalArgumentException(
                    "ユーザーID・記事IDは必須です。");
        }

        articleTemplateCssRepository
                .deleteByUserIdAndArticleId(userId, articleId);
    }
}
