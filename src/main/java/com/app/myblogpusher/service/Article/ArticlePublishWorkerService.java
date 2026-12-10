/**
 * 1記事分のGitHub投稿処理を担当するサービス
 *
 * 投稿ステータスとGitHub APIの投稿可否を確認し、
 * 記事の生成、GitHubへの投稿、投稿成功後のDB更新を実行する。
 * 投稿失敗時は記事をエラー状態に更新する。
 */
package com.app.myblogpusher.service.Article;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;

import com.app.myblogpusher.entity.UserRepositoryEntity;
import com.app.myblogpusher.entity.Article.ArticleEntity;
import com.app.myblogpusher.entity.Article.ArticleWorkEntity;
import com.app.myblogpusher.service.ApplicationErrorLogService;
import com.app.myblogpusher.service.Facade.GitHubFacadeService;
import com.app.myblogpusher.service.Github.GitHubActionsService;
import com.app.myblogpusher.service.Github.GitHubPushService;

@Service
public class ArticlePublishWorkerService {

    @Autowired
    private ArticleWorkService articleWorkService;

    @Autowired
    private ArticleService articleService;

    @Autowired
    private ArticleTemplateService articleTemplateService;

    @Autowired
    private GitHubFacadeService gitHubFacadeService;

    @Autowired
    private GitHubActionsService gitHubActionsService;

    @Autowired
    private ApplicationErrorLogService applicationErrorLogService;

    /**
     * 1記事分の投稿処理を実行する。
     *
     * 投稿に失敗した場合は、記事をエラー状態に更新する。
     */
    public void publish(
            UserRepositoryEntity repo,
            String cipherKey,
            ArticleWorkEntity work,
            String thumbnailUrl) {

        try {

            System.err.println(
                    "### ArticlePublishWorkerService.publish START ### workId="
                            + work.getWorkId());

            // 投稿処理中(status=1)のWorkだけを投稿する。
            // 非同期処理開始後にstatusが変更された場合の誤投稿を防ぐ。
            if (work.getStatus() == null || work.getStatus() != 1) {
                return;
            }

            // GitHub APIで投稿可能か確認する。
            if (!gitHubFacadeService.canPublish(repo, cipherKey)) {
                articleWorkService.updatePublishError(
                        work.getWorkId(),
                        "GITHUB_PERMISSION_CHECK_FAILED",
                        "GitHub APIで投稿権限を確認できませんでした。",
                        "GitHub APIへの投稿権限確認に失敗しました。",
                        work.getUserId());
                return;
            }

            // ArticleWorkのカテゴリー経路を取得する。
            String categoryPath = work.getHugoPath();

            // ArticleWork.articleIdを基準に元の記事を取得する。
            // カテゴリー変更後のhugoPathではなく、元の記事そのものを特定する。
            ArticleEntity existingArticle = null;

            if (work.getArticleId() != null) {
                existingArticle = articleService.findById(
                        work.getArticleId());
            }

            // GitHub投稿用のArticleをメモリ上だけで作成する。
            ArticleEntity article = new ArticleEntity();
            article.setUserId(work.getUserId());
            article.setTitle(work.getTitle());
            article.setSlug(work.getSlug());
            article.setHugoPath(categoryPath);
            article.setContent(
                    applyThumbnailToFrontMatter(
                            work.getContent(),
                            thumbnailUrl));
            article.setThumbnailUrl(thumbnailUrl);

            // 投稿前のテンプレート設定を、GitHub記事生成処理へ渡す。
            articleTemplateService.findByWorkId(
                    work.getUserId(),
                    work.getWorkId())
                    .ifPresent(template -> {
                        article.setTemplateId(template.getTemplateId());
                        article.setTemplateBackgroundImageAssetId(
                                template.getBackgroundImageAssetId());
                    });

            GitHubPushService.PushResult pushResult =
                    gitHubFacadeService.pushArticle(
                            repo,
                            cipherKey,
                            article,
                            existingArticle,
                            existingArticle == null,
                            work.getSlug(),
                            work.getWorkId());

            gitHubActionsService.waitForDeployment(
                    repo,
                    cipherKey,
                    pushResult.commitSha());

            articleService.completePublish(
                    work,
                    work.getSlug(),
                    thumbnailUrl,
                    pushResult.cssPath());

            System.err.println(
                    "[PUBLISH_DEBUG] workId=" + work.getWorkId()
                            + " step=complete_publish_returned");

        } catch (Exception e) {

            System.err.println(
                    "### ArticlePublishWorkerService.publish CATCH ### workId="
                            + work.getWorkId());

            applicationErrorLogService.recordAsync(
                    e,
                    work.getUserId(),
                    "ArticlePublishWorkerService.publish");

            String errorMessage = e.getClass().getSimpleName()
                    + ": " + e.getMessage();

            java.io.StringWriter stringWriter = new java.io.StringWriter();

            e.printStackTrace(new java.io.PrintWriter(stringWriter));

            articleWorkService.updatePublishError(
                    work.getWorkId(),
                    e.getClass().getSimpleName(),
                    errorMessage,
                    stringWriter.toString(),
                    work.getUserId());
        }
    }

    /**
     * 記事のFront MatterへサムネイルURLを設定する。
     *
     * 既存のimageがあれば置き換え、
     * 存在しなければFront Matterへ追加する。
     */
    private String applyThumbnailToFrontMatter(
            String content,
            String thumbnailUrl) {

        if (content == null
                || thumbnailUrl == null
                || thumbnailUrl.isBlank()) {
            return content;
        }

        final String escapedThumbnailUrl = thumbnailUrl
                .replace("\\", "\\\\")
                .replace("\"", "\\\"");

        final String imageLine = "image = \"" + escapedThumbnailUrl + "\"";

        final String frontMatterEnd = "\n+++\n";
        final int endIndex = content.indexOf(frontMatterEnd);

        if (endIndex == -1) {
            return content;
        }

        String frontMatter = content.substring(0, endIndex);
        String[] lines = frontMatter.split("\n", -1);
        StringBuilder updatedFrontMatter = new StringBuilder();
        boolean replaced = false;

        for (String line : lines) {
            if (line.trim().startsWith("image =")) {
                updatedFrontMatter.append(imageLine);
                replaced = true;
            } else {
                updatedFrontMatter.append(line);
            }

            updatedFrontMatter.append('\n');
        }

        if (!replaced) {
            updatedFrontMatter
                    .append(imageLine)
                    .append('\n');
        }

        return updatedFrontMatter.toString()
                + content.substring(endIndex);
    }
}