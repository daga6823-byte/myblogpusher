/**
 * image_folderテーブルへのアクセスを担当するリポジトリ
 */
package com.app.myblogpusher.repository;

import java.util.List;
import java.util.Optional;

import org.springframework.data.jpa.repository.JpaRepository;

import com.app.myblogpusher.entity.ImageFolderEntity;

public interface ImageFolderRepository
		extends JpaRepository<ImageFolderEntity, Long> {

	List<ImageFolderEntity> findByUserIdOrderByFolderPathAsc(Long userId);

	Optional<ImageFolderEntity> findByUserIdAndFolderPath(
			Long userId,
			String folderPath);

	Optional<ImageFolderEntity> findByUserIdAndParentFolderIdAndFolderName(
			Long userId,
			Long parentFolderId,
			String folderName);
}