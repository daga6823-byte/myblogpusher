/**
 * テンプレートの列情報のDB操作を担当するRepository
 *
 * テンプレートごとの行別の列番号や列の幅を管理する。
 */
package com.app.myblogpusher.repository.Template;

import java.util.List;

import org.springframework.data.jpa.repository.JpaRepository;

import com.app.myblogpusher.entity.Template.TemplateColumnEntity;

public interface TemplateColumnRepository extends JpaRepository<TemplateColumnEntity, Long> {

	/**
	 * テンプレートの指定行の列情報を列番号の昇順で取得する。
	 */
	List<TemplateColumnEntity> findByTemplateIdAndRowNumberOrderByColumnNumberAsc(
			Long templateId, Integer rowNumber);

	/**
	 * 指定行の指定列番号以降の列情報を列番号の降順で取得する。
	 *
	 * 途中挿入時に後方の列から番号を振り直すために使用する。
	 */
	List<TemplateColumnEntity> findByTemplateIdAndRowNumberAndColumnNumberGreaterThanEqualOrderByColumnNumberDesc(
			Long templateId, Integer rowNumber, Integer columnNumber);

	/**
	 * テンプレートに属する列情報をすべて削除する。
	 */
	void deleteByTemplateId(Long templateId);

	/**
	 * 指定行の指定列番号の列情報を削除する。
	 */
	void deleteByTemplateIdAndRowNumberAndColumnNumber(
			Long templateId, Integer rowNumber, Integer columnNumber);

	/**
	 * テンプレートの全行の列情報を行番号・列番号の昇順で取得する。
	 */
	List<TemplateColumnEntity> findByTemplateIdOrderByRowNumberAscColumnNumberAsc(
			Long templateId);
}