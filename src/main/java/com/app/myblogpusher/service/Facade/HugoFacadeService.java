/**
 * Hugoの記事ファイル生成の窓口となるサービス
 *
 * 記事Markdownの作成の流れを制御し、
 * _index.mdの生成はHugoCategoryIndexService、
 * テンプレートの反映はHugoTemplateApplyService、
 * テンプレートCSSの保存はHugoTemplateCssWriter、
 * 記事の移動はHugoArticleMoveService、
 * Hugoパスの生成はHugoArticlePathServiceへ委譲する。
 */

package com.app.myblogpusher.service.Facade;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.Map;

import org.eclipse.jgit.api.Git;
import org.eclipse.jgit.api.errors.GitAPIException;
import org.springframework.stereotype.Service;

import com.app.myblogpusher.entity.Article.ArticleEntity;
import com.app.myblogpusher.service.Hugo.HugoArticleMoveService;
import com.app.myblogpusher.service.Hugo.HugoArticlePathService;
import com.app.myblogpusher.service.Hugo.HugoCategoryIndexService;
import com.app.myblogpusher.service.Hugo.HugoTemplateApplyService;
import com.app.myblogpusher.service.Hugo.HugoTemplateCssWriter;
import com.app.myblogpusher.util.HugoFrontMatterUtil;

import lombok.RequiredArgsConstructor;

@Service
@RequiredArgsConstructor
public class HugoFacadeService {

    private final HugoCategoryIndexService hugoCategoryIndexService;

    private final HugoTemplateApplyService hugoTemplateApplyService;

    private final HugoTemplateCssWriter hugoTemplateCssWriter;

    private final HugoArticleMoveService hugoArticleMoveService;

    private final HugoArticlePathService hugoArticlePathService;

    /**
     * 記事Markdownと記事専用CSSを作成する。
     *
     * @return 記事専用CSSの保存先。テンプレート未使用時はnull
     */
    public String createArticle(
            Git git,
            String repoPath,
            ArticleEntity article,
            String slug,
            Long workId)
            throws IOException, GitAPIException {

        String categoryPath = article.getHugoPath();

        hugoCategoryIndexService.createCategoryIndexesRecursively(
                git,
                repoPath,
                categoryPath,
                article.getUserId());

        String hugoPath = article.getHugoPath() + "/" + slug;

        Path contentPath = Paths.get(
                repoPath,
                "content",
                hugoPath + ".md");

        contentPath.getParent().toFile().mkdirs();

        String content = article.getContent();
        Map<String, String> rendered = null;
        String cssPath = null;

        if (article.getTemplateId() != null) {

            HugoTemplateApplyService.TemplateApplyResult result =
                    hugoTemplateApplyService.apply(
                            article,
                            content,
                            workId);

            content = result.content();
            rendered = result.rendered();
        }

        if (rendered != null) {
            cssPath = hugoTemplateCssWriter.save(
                    git,
                    repoPath,
                    contentPath,
                    rendered);

            content = HugoFrontMatterUtil.appendTemplateCss(
                    content,
                    cssPath);
        }

        // 記事Markdownを保存する。
        Files.write(
                contentPath,
                content.getBytes(StandardCharsets.UTF_8));

        // 記事Markdownと記事専用CSSをまとめてGitに追加する。
        git.add()
                .addFilepattern(".")
                .call();

        return cssPath;
    }

    /**
     * 記事のHugoパスを生成する
     *
     * 例：
     * movie/batman/gadget/grapple-gun
     */
    public String buildArticlePath(
            Long categoryGroupId,
            String slug) {

        return hugoArticlePathService.buildArticlePath(categoryGroupId, slug);
    }

    /**
     * 既存記事のHugoファイルを新しいカテゴリー経路へ移動する。
     *
     * 移動元はArticleに保存されたフルパス、
     * 移動先はカテゴリー経路とslugを結合したフルパスを受け取る。
     */
    public void moveArticle(
            Git git,
            String repoPath,
            String oldHugoPath,
            String newHugoPath)
            throws IOException, GitAPIException {

        hugoArticleMoveService.moveArticle(git, repoPath, oldHugoPath, newHugoPath);
    }
}