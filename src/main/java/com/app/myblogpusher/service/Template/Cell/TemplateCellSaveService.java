
/**
 * テンプレートのセル保存を担当するサービス
 *
 * セルの配置位置、結合範囲、既存セルとの重複を検証して保存する。
 */
package com.app.myblogpusher.service.Template.Cell;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.app.myblogpusher.entity.Template.TemplateCellEntity;
import com.app.myblogpusher.entity.Template.TemplateColumnEntity;
import com.app.myblogpusher.entity.Template.TemplateRowEntity;
import com.app.myblogpusher.repository.Template.TemplateCellRepository;
import com.app.myblogpusher.repository.Template.TemplateColumnRepository;
import com.app.myblogpusher.repository.Template.TemplateRowRepository;

import lombok.RequiredArgsConstructor;

@Service
@RequiredArgsConstructor
@Transactional
public class TemplateCellSaveService {

	private final TemplateCellRepository templateCellRepository;
	private final TemplateRowRepository templateRowRepository;
	private final TemplateColumnRepository templateColumnRepository;
	private final TemplateCellQueryService templateCellQueryService;

	/**
	 * セル情報を保存する。
	 *
	 * 配置位置、結合範囲、既存セルとの重複を検証してから保存する。
	 */
	public TemplateCellEntity saveCell(TemplateCellEntity cell) {

		if (cell.getTemplateId() == null
				|| cell.getRowNumber() == null
				|| cell.getColumnNumber() == null
				|| cell.getRowSpan() == null
				|| cell.getColumnSpan() == null
				|| cell.getRowNumber() < 1
				|| cell.getColumnNumber() < 1
				|| cell.getRowSpan() < 1
				|| cell.getColumnSpan() < 1) {
			throw new IllegalArgumentException("セルの配置情報が不正です。");
		}

		List<TemplateRowEntity> rows = templateRowRepository
				.findByTemplateIdOrderByRowNumberAsc(cell.getTemplateId());

		int endRow = cell.getRowNumber() + cell.getRowSpan() - 1;
		int endColumn = cell.getColumnNumber() + cell.getColumnSpan() - 1;

		if (endRow > rows.size()) {
		    throw new IllegalArgumentException("セルの結合範囲がレイアウトの範囲外です。");
		}

		// 結合範囲内の行番号が実際に存在することを確認する。
		for (int rowNumber = cell.getRowNumber(); rowNumber <= endRow; rowNumber++) {

			final int targetRow = rowNumber;

			if (rows.stream().noneMatch(row -> row.getRowNumber() == targetRow)) {
				throw new IllegalArgumentException("セルの配置先の行が存在しません。");
			}
		}

		// 結合範囲内の各行に必要な列が存在することを確認する。
		for (int rowNumber = cell.getRowNumber(); rowNumber <= endRow; rowNumber++) {

		    List<TemplateColumnEntity> columns = templateColumnRepository
		            .findByTemplateIdAndRowNumberOrderByColumnNumberAsc(
		                    cell.getTemplateId(), rowNumber);

		    for (int columnNumber = cell.getColumnNumber();
		            columnNumber <= endColumn;
		            columnNumber++) {

		        final int targetColumn = columnNumber;

		        if (columns.stream().noneMatch(
		                column -> column.getColumnNumber() == targetColumn)) {
		            throw new IllegalArgumentException("セルの配置先の列が存在しません。");
		        }
		    }
		}

		// 既存セルと結合範囲が重複していないことを確認する。
		List<TemplateCellEntity> existingCells = templateCellQueryService.getCells(cell.getTemplateId());

		for (TemplateCellEntity existing : existingCells) {

			// 更新対象自身は重複判定から除外する。
			if (cell.getCellId() != null
					&& cell.getCellId().equals(existing.getCellId())) {
				continue;
			}

			int existingEndRow = existing.getRowNumber() + existing.getRowSpan() - 1;
			int existingEndColumn = existing.getColumnNumber()
					+ existing.getColumnSpan() - 1;

			boolean rowOverlap = cell.getRowNumber() <= existingEndRow
					&& endRow >= existing.getRowNumber();

			boolean columnOverlap = cell.getColumnNumber() <= existingEndColumn
					&& endColumn >= existing.getColumnNumber();

			if (rowOverlap && columnOverlap) {
				throw new IllegalArgumentException("既存のセルと配置範囲が重複しています。");
			}
		}

		return templateCellRepository.save(cell);
	}

	/**
	 * 既存セルの種類・内容・装飾を更新する。
	 *
	 * セルの取得、種類変更に伴う不要情報のクリア、
	 * 装飾設定の反映を行い、既存の保存処理へ委譲する。
	 */
	public TemplateCellEntity updateCell(
			Long templateId,
			Long cellId,
			String cellType,
			String cellContent,
			String variableName,
			Long imageAssetId,
			BigDecimal imageWidth,
			BigDecimal imageHeight,
			String textColor,
			String backgroundColor,
			boolean clearBackgroundColor,
			BigDecimal fontSize,
			boolean clearFontSize,
			String fontWeight,
			String textStrokeColor,
			BigDecimal textStrokeWidth,
			String textAlign,
			String verticalAlign) {

		if (templateId == null || cellId == null) {
			throw new IllegalArgumentException(
					"テンプレートIDとセルIDは必須です。");
		}

		// 指定テンプレートに属する既存セルを取得する。
		TemplateCellEntity cell = templateCellQueryService
				.getCells(templateId)
				.stream()
				.filter(item -> cellId.equals(item.getCellId()))
				.findFirst()
				.orElseThrow(() -> new IllegalArgumentException("対象のセルが見つかりません。"));

		// セル種類が指定された場合だけ種類と内容を更新する。
		if (cellType != null) {

			cell.setCellType(cellType);

			switch (cellType) {
			case "TEXT":
				cell.setCellContent(cellContent);
				cell.setVariableName(null);
				cell.setImageAssetId(null);
				cell.setImageWidth(null);
				cell.setImageHeight(null);
				break;

			case "VARIABLE":
				cell.setCellContent(null);
				cell.setVariableName(variableName);
				cell.setImageAssetId(null);
				cell.setImageWidth(null);
				cell.setImageHeight(null);
				break;

			case "IMAGE":
				cell.setCellContent(null);
				cell.setVariableName(null);
				cell.setImageAssetId(imageAssetId);
				cell.setImageWidth(imageWidth);
				cell.setImageHeight(imageHeight);
				break;

			case "EMPTY":
				cell.setCellContent(null);
				cell.setVariableName(null);
				cell.setImageAssetId(null);
				cell.setImageWidth(null);
				cell.setImageHeight(null);
				break;

			default:
				throw new IllegalArgumentException(
						"不正なセル種類です。");
			}
		}

		// 指定された装飾項目だけを更新する。
		if (textColor != null) {
			cell.setTextColor(textColor);
		}

		if (clearBackgroundColor) {
			cell.setBackgroundColor(null);
		} else if (backgroundColor != null) {
			cell.setBackgroundColor(backgroundColor);
		}

		if (clearFontSize) {
			cell.setFontSize(null);
		} else if (fontSize != null) {
			cell.setFontSize(fontSize);
		}

		if (fontWeight != null) {
			cell.setFontWeight(fontWeight);
		}

		if (textStrokeColor != null) {
			cell.setTextStrokeColor(textStrokeColor);
		}

		if (textStrokeWidth != null) {
			cell.setTextStrokeWidth(textStrokeWidth);
		}

		if (textAlign != null) {
			cell.setTextAlign(textAlign);
		}

		if (verticalAlign != null) {
			cell.setVerticalAlign(verticalAlign);
		}

		// 配置・結合範囲・重複検証を含む既存保存処理を利用する。
		return saveCell(cell);
	}

	/**
	 * 未登録の空白セルを一括登録する。
	 *
	 * 行・列の全交差位置を確認し、既存セルと結合セルの占有範囲を除いた
	 * 未登録位置にEMPTYセルを登録する。
	 */
	public void registerEmptyCells(Long templateId) {

		if (templateId == null) {
			throw new IllegalArgumentException("テンプレートIDは必須です。");
		}

		List<TemplateRowEntity> rows = templateRowRepository
				.findByTemplateIdOrderByRowNumberAsc(templateId);

		List<TemplateCellEntity> existingCells = templateCellQueryService.getCells(templateId);

		Set<String> occupied = new HashSet<>();

		// 既存セルと結合セルの占有範囲を記録する。
		for (TemplateCellEntity cell : existingCells) {

			int rowSpan = cell.getRowSpan();
			int columnSpan = cell.getColumnSpan();

			for (int row = cell.getRowNumber(); row < cell.getRowNumber() + rowSpan; row++) {

				for (int column = cell.getColumnNumber(); column < cell.getColumnNumber() + columnSpan; column++) {

					occupied.add(row + ":" + column);
				}
			}
		}

		List<TemplateCellEntity> emptyCells = new ArrayList<>();

		// 未登録位置だけEMPTYセルを作成する。
		for (TemplateRowEntity row : rows) {

		    List<TemplateColumnEntity> columns = templateColumnRepository
		            .findByTemplateIdAndRowNumberOrderByColumnNumberAsc(
		                    templateId, row.getRowNumber());

		    for (TemplateColumnEntity column : columns) {

				String position = row.getRowNumber()
						+ ":" + column.getColumnNumber();

				if (occupied.contains(position)) {
					continue;
				}

				TemplateCellEntity cell = new TemplateCellEntity();
				cell.setTemplateId(templateId);
				cell.setRowNumber(row.getRowNumber());
				cell.setColumnNumber(column.getColumnNumber());
				cell.setRowSpan(1);
				cell.setColumnSpan(1);
				cell.setCellType("EMPTY");

				emptyCells.add(cell);
			}
		}

		if (!emptyCells.isEmpty()) {
			templateCellRepository.saveAll(emptyCells);
		}
	}

}
