/**
 * image_assetテーブルへのアクセスを担当するリポジトリ
 */

package com.app.myblogpusher.repository;

import java.util.List;
import java.util.Optional;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import com.app.myblogpusher.entity.ImageAssetEntity;

public interface ImageAssetRepository extends JpaRepository<ImageAssetEntity, Long> {

	List<ImageAssetEntity> findByUserIdOrderByUploadDateDesc(Long userId);

	/**
	 * ユーザーの画像に登録されたフォルダー名を重複なしで取得する。
	 */
	@Query("SELECT DISTINCT i.folderName FROM ImageAssetEntity i "
			+ "WHERE i.userId = :userId "
			+ "AND i.folderName IS NOT NULL "
			+ "AND i.folderName <> '' "
			+ "ORDER BY i.folderName")
	List<String> findDistinctFolderNamesByUserId(
			@Param("userId") Long userId);

	Page<ImageAssetEntity> findByUserIdOrderByUploadDateDesc(
			Long userId,
			Pageable pageable);

	List<ImageAssetEntity> findByUserIdAndFolderIdOrderByUploadDateDesc(
			Long userId,
			Long folderId);

	Page<ImageAssetEntity> findByUserIdAndFolderIdOrderByUploadDateDesc(
			Long userId,
			Long folderId,
			Pageable pageable);

	List<ImageAssetEntity> findByUserIdAndFolderIdInOrderByUploadDateDesc(
			Long userId,
			List<Long> folderIds);

	@Query("SELECT i FROM ImageAssetEntity i "
			+ "WHERE i.userId = :userId "
			+ "AND (i.folderName = :folderPath "
			+ "OR LOCATE(CONCAT(:folderPath, '/'), i.folderName) = 1)")
	List<ImageAssetEntity> findByUserIdAndFolderPathTree(
			@Param("userId") Long userId,
			@Param("folderPath") String folderPath);

	/**
	 * ログインユーザーが所有する画像を画像IDで取得する。
	 */
	Optional<ImageAssetEntity> findByImageIdAndUserId(
			Long imageId,
			Long userId);

}