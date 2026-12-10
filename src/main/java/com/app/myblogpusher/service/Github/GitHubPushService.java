/**
 * 記事をGitHubリポジトリにMarkdownファイルとしてプッシュするサービス
 *
 * 記事のHugoパス移動、Markdown生成の呼び出し、commit、pushを担当する。
 * リポジトリの準備はGitWorkspaceServiceへ、
 * Hugo用Markdown生成はHugoArticleServiceへ委譲する。
 */

package com.app.myblogpusher.service.Github;

import java.io.IOException;

import org.eclipse.jgit.api.Git;
import org.eclipse.jgit.api.errors.GitAPIException;
import org.eclipse.jgit.revwalk.RevCommit;
import org.springframework.stereotype.Service;

import com.app.myblogpusher.entity.UserRepositoryEntity;
import com.app.myblogpusher.entity.Article.ArticleEntity;
import com.app.myblogpusher.service.Facade.HugoFacadeService;

@Service
public class GitHubPushService {

    public record PushResult(
            String commitSha,
            String cssPath) {
    }

    private final GitWorkspaceService gitWorkspaceService;
    private final HugoFacadeService hugoArticleService;

    public GitHubPushService(
            GitWorkspaceService gitWorkspaceService,
            HugoFacadeService hugoArticleService) {

        this.gitWorkspaceService = gitWorkspaceService;
        this.hugoArticleService = hugoArticleService;
    }

    /**
     * 記事をMarkdownファイルとしてGitHubへプッシュ
     */
    public PushResult pushArticle(
            UserRepositoryEntity repoEntity,
            String cipherKey,
            ArticleEntity article,
            ArticleEntity existingArticle,
            boolean newArticle,
            String slug,
            Long workId)
            throws IOException, GitAPIException {

        try (GitWorkspace workspace = gitWorkspaceService.open(
                repoEntity,
                cipherKey)) {

            Git git = workspace.getGit();
            String repoPath = workspace.getRepoPath();

            System.out.println("=== GitHubPushService.pushArticle ===");
            System.out.println("newArticle       = " + newArticle);
            System.out.println("article.articleId = " + article.getArticleId());
            System.out.println("article.slug      = " + article.getSlug());
            System.out.println("article.hugoPath  = " + article.getHugoPath());

            if (existingArticle != null) {
                System.out.println("existingArticle.articleId = "
                        + existingArticle.getArticleId());
                System.out.println("existingArticle.hugoPath  = "
                        + existingArticle.getHugoPath());
            } else {
                System.out.println("existingArticle = null");
            }

            // カテゴリー経路とslugを結合してGitHub上の記事フルパスを生成する。
            String newHugoPath = article.getHugoPath() + "/" + slug;

            // 既存記事のカテゴリー変更やslug変更があれば、記事ファイルを移動する。
            if (existingArticle != null
                    && existingArticle.getHugoPath() != null
                    && !existingArticle.getHugoPath().equals(newHugoPath)) {

                System.out.println("=== Hugoパス変更検出 ===");
                System.out.println("旧パス: " + existingArticle.getHugoPath());
                System.out.println("新パス: " + newHugoPath);

                hugoArticleService.moveArticle(
                        git,
                        repoPath,
                        existingArticle.getHugoPath(),
                        newHugoPath);
            }

            String cssPath = hugoArticleService.createArticle(
                    git,
                    repoPath,
                    article,
                    slug,
                    workId);

            String commitMessage = newArticle
                    ? "Add article: "
                    : "Update article: ";

            RevCommit commit = git.commit()
                    .setMessage(commitMessage + article.getSlug())
                    .setAuthor(
                            "Myblogpusher",
                            "noreply@myblogpusher.local")
                    .call();

            workspace.push();

            return new PushResult(commit.getName(), cssPath);
        }
    }
}