
/**
 * テンプレートの列レイアウト管理を担当するサービス
 *
 * 列の取得・保存・追加・削除を行う。
 * 列の追加・削除に伴うセルの配置と結合範囲の調整も担当する。
 */
package com.app.myblogpusher.service.Template;

import java.math.BigDecimal;
import java.util.List;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.app.myblogpusher.entity.Template.TemplateCellEntity;
import com.app.myblogpusher.entity.Template.TemplateColumnEntity;
import com.app.myblogpusher.repository.Template.TemplateCellRepository;
import com.app.myblogpusher.repository.Template.TemplateColumnRepository;

import lombok.RequiredArgsConstructor;

@Service
@RequiredArgsConstructor
@Transactional
public class TemplateColumnLayoutService {

	private final TemplateColumnRepository templateColumnRepository;
	private final TemplateCellRepository templateCellRepository;

	/**
	 * 指定行の列情報を取得する。
	 */
	@Transactional(readOnly = true)
	public List<TemplateColumnEntity> getColumns(Long templateId, Integer rowNumber) {
		if (templateId == null || rowNumber == null || rowNumber < 1) {
			throw new IllegalArgumentException("行の指定が不正です。");
		}

		return templateColumnRepository
				.findByTemplateIdAndRowNumberOrderByColumnNumberAsc(templateId, rowNumber);
	}
	
	/**
	 * 全行の列情報を取得する。
	 */
	@Transactional(readOnly = true)
	public List<TemplateColumnEntity> getColumns(Long templateId) {
	    if (templateId == null) {
	        throw new IllegalArgumentException("テンプレートの指定が不正です。");
	    }

	    return templateColumnRepository
	            .findByTemplateIdOrderByRowNumberAscColumnNumberAsc(templateId);
	}

	/**
	 * 列情報を保存する。
	 */
	public TemplateColumnEntity saveColumn(TemplateColumnEntity column) {
		if (column.getTemplateId() == null
				|| column.getRowNumber() == null
				|| column.getRowNumber() < 1
				|| column.getColumnNumber() == null
				|| column.getColumnNumber() < 1) {
			throw new IllegalArgumentException("列情報が不正です。");
		}

		return templateColumnRepository.save(column);
	}

	/**
	 * 指定行の指定列の幅を更新する。
	 *
	 * 幅がNULLの場合はautoに戻す。
	 */
	public TemplateColumnEntity updateColumnSize(
			Long templateId,
			Integer rowNumber,
			Integer columnNumber,
			BigDecimal width,
			String widthUnit) {

		if (templateId == null || rowNumber == null || rowNumber < 1
				|| columnNumber == null || columnNumber < 1) {
			throw new IllegalArgumentException("列の指定が不正です。");
		}

		if (width == null) {
			widthUnit = "auto";
		} else {
			if (width.compareTo(BigDecimal.ZERO) <= 0) {
				throw new IllegalArgumentException("列の幅は0より大きい値を指定してください。");
			}

			if (widthUnit == null
					|| !List.of("px", "%", "rem", "em", "vw", "vh", "fr")
							.contains(widthUnit)) {
				throw new IllegalArgumentException("列の幅の単位が不正です。");
			}
		}

		TemplateColumnEntity column = getColumns(templateId, rowNumber).stream()
				.filter(item -> item.getColumnNumber().equals(columnNumber))
				.findFirst()
				.orElseThrow(() -> new IllegalArgumentException("対象の列が見つかりません。"));

		column.setWidth(width);
		column.setWidthUnit(widthUnit);

		return templateColumnRepository.save(column);
	}

	/**
	 * 指定行の選択セルを基準に列を削除する。
	 *
	 * 結合セルの場合は、その結合範囲全体を削除対象とする。
	 * 削除範囲に部分的に重なる別の結合セルがある場合は削除を拒否する。
	 */
	public void deleteColumn(
			Long templateId,
			Integer rowNumber,
			Integer columnNumber,
			Long cellId) {

		if (templateId == null || rowNumber == null || rowNumber < 1
				|| columnNumber == null || columnNumber < 1 || cellId == null) {
			throw new IllegalArgumentException("列の削除位置が不正です。");
		}

		TemplateCellEntity selectedCell = templateCellRepository.findById(cellId)
				.filter(cell -> cell.getTemplateId().equals(templateId))
				.orElseThrow(() -> new IllegalArgumentException("選択セルが見つかりません。"));

		// 選択位置がセルの結合範囲内であることを確認する。
		if (rowNumber < selectedCell.getRowNumber()
				|| rowNumber >= selectedCell.getRowNumber() + selectedCell.getRowSpan()
				|| columnNumber < selectedCell.getColumnNumber()
				|| columnNumber >= selectedCell.getColumnNumber() + selectedCell.getColumnSpan()) {
			throw new IllegalArgumentException("選択セルの位置が一致しません。");
		}

		int startRow = selectedCell.getRowNumber();
		int endRow = startRow + selectedCell.getRowSpan() - 1;
		int startColumn = selectedCell.getColumnNumber();
		int endColumn = startColumn + selectedCell.getColumnSpan() - 1;
		int deleteCount = selectedCell.getColumnSpan();

		// 削除対象の行にかかっているセルを取得する。
		List<TemplateCellEntity> cells = templateCellRepository
				.findByTemplateIdOrderByRowNumberAscColumnNumberAsc(templateId)
				.stream()
				.filter(cell -> cell.getRowNumber() <= endRow
						&& cell.getRowNumber() + cell.getRowSpan() > startRow)
				.toList();

		List<TemplateCellEntity> deleteCells = new java.util.ArrayList<>();
		List<TemplateCellEntity> shiftCells = new java.util.ArrayList<>();

		for (TemplateCellEntity cell : cells) {
			if (cell.getCellId().equals(cellId)) {
				deleteCells.add(cell);
				continue;
			}

			int cellEndColumn = cell.getColumnNumber() + cell.getColumnSpan() - 1;

			boolean overlapsColumns = cell.getColumnNumber() <= endColumn
					&& cellEndColumn >= startColumn;

			if (!overlapsColumns) {
				if (cell.getColumnNumber() > endColumn) {
					// 削除範囲より右側のセルを左へ詰める。
					shiftCells.add(cell);
				}
				continue;
			}

			// 削除範囲と部分的に重なる結合セルは操作できない。
			boolean fullyInside = cell.getColumnNumber() >= startColumn
					&& cellEndColumn <= endColumn;

			boolean fullyInsideRows = cell.getRowNumber() >= startRow
					&& cell.getRowNumber() + cell.getRowSpan() - 1 <= endRow;

			if (!fullyInside || !fullyInsideRows) {
				throw new IllegalArgumentException(
						"削除範囲に別の結合セルが含まれています。結合セル全体を選択してください。");
			}

			deleteCells.add(cell);
		}

		// セル情報を削除する。
		templateCellRepository.deleteAll(deleteCells);
		templateCellRepository.flush();

		// 削除範囲より右側のセルを後方から左へ詰める。
		shiftCells.stream()
				.sorted((a, b) -> Integer.compare(b.getColumnNumber(), a.getColumnNumber()))
				.forEach(cell -> {
					cell.setColumnNumber(cell.getColumnNumber() - deleteCount);
					templateCellRepository.saveAndFlush(cell);
				});

		// 結合セルが占めていた列を、結合範囲の全行から削除する。
		for (int targetRow = startRow; targetRow <= endRow; targetRow++) {

			for (int targetColumn = startColumn; targetColumn <= endColumn; targetColumn++) {
				templateColumnRepository.deleteByTemplateIdAndRowNumberAndColumnNumber(
						templateId, targetRow, targetColumn);
			}

			// 後続列を番号の降順で取得し、前方へ詰める。
			List<TemplateColumnEntity> targetColumns = templateColumnRepository
					.findByTemplateIdAndRowNumberAndColumnNumberGreaterThanEqualOrderByColumnNumberDesc(
							templateId, targetRow, endColumn + 1);

			for (TemplateColumnEntity column : targetColumns) {
				column.setColumnNumber(column.getColumnNumber() - deleteCount);
				templateColumnRepository.saveAndFlush(column);
			}
		}
	}

	/**
	 * 指定行の指定位置に列を挿入する。
	 *
	 * 挿入位置以降の列情報とセルを後方へ移動する。
	 * 挿入位置をまたぐ結合セルは結合範囲を拡張する。
	 */
	public TemplateColumnEntity insertColumn(
	        Long templateId,
	        Integer rowNumber,
	        Integer columnNumber) {

	    if (templateId == null || rowNumber == null || rowNumber < 1
	            || columnNumber == null || columnNumber < 1) {
	        throw new IllegalArgumentException("列の挿入位置が不正です。");
	    }

	    List<TemplateColumnEntity> columns = getColumns(templateId, rowNumber);

	    if (columnNumber > columns.size() + 1) {
	        throw new IllegalArgumentException("列の挿入位置が不正です。");
	    }

	    // 指定行にかかっているセルを取得する。
	    List<TemplateCellEntity> cells = templateCellRepository
	            .findByTemplateIdOrderByRowNumberAscColumnNumberAsc(templateId)
	            .stream()
	            .filter(cell -> cell.getRowNumber() <= rowNumber
	                    && cell.getRowNumber() + cell.getRowSpan() > rowNumber)
	            .toList();

	    // 既存の列情報を後方から移動する。
	    List<TemplateColumnEntity> shiftColumns = templateColumnRepository
	            .findByTemplateIdAndRowNumberAndColumnNumberGreaterThanEqualOrderByColumnNumberDesc(
	                    templateId, rowNumber, columnNumber);

	    for (TemplateColumnEntity column : shiftColumns) {
	        column.setColumnNumber(column.getColumnNumber() + 1);
	        templateColumnRepository.saveAndFlush(column);
	    }

	    // 挿入位置以降のセルを後方へ移動する。
	    for (TemplateCellEntity cell : cells) {

	        int startColumn = cell.getColumnNumber();
	        int endColumn = startColumn + cell.getColumnSpan() - 1;

	        if (startColumn >= columnNumber) {
	            cell.setColumnNumber(startColumn + 1);
	            templateCellRepository.saveAndFlush(cell);

	        } else if (endColumn >= columnNumber) {
	            // 挿入位置をまたぐ結合セルの範囲を拡張する。
	            cell.setColumnSpan(cell.getColumnSpan() + 1);
	            templateCellRepository.saveAndFlush(cell);
	        }
	    }

	    // 新しい列を指定行に登録する。
	    TemplateColumnEntity newColumn = new TemplateColumnEntity();
	    newColumn.setTemplateId(templateId);
	    newColumn.setRowNumber(rowNumber);
	    newColumn.setColumnNumber(columnNumber);
	    newColumn.setWidthUnit("fr");

	    return templateColumnRepository.save(newColumn);
	}

}
