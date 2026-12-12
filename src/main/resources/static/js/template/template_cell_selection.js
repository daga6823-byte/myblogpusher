/**
 * テンプレートセルの選択管理を担当する。
 *
 * マウス操作では2クリックによる矩形選択を、
 * タッチ操作ではタップによる個別の追加・解除を管理する。
 *
 * 選択セルの装飾値、行高・列幅、セル内容を編集欄へ反映する。
 *
 * セル種類の変更・内容のDB保存は template_cell_type.js に委譲する。
 */
import { templateState } from "./template_state.js";

import { restoreCellStyle } from "../facade/template_cell_style_facade.js";

// 矩形選択の開始セルを管理する。
let selectionStartCell = null;

/**
 * 選択セルが属する行高・列幅をツールバーへ反映する。
 */
function restoreSelectedCellSize(cell) {

	const rowHeightInput = document.getElementById("rowHeightInput");
	const rowHeightUnit = document.getElementById("rowHeightUnit");
	const columnWidthInput = document.getElementById("columnWidthInput");
	const columnWidthUnit = document.getElementById("columnWidthUnit");

	if (!cell) {
		if (rowHeightInput) rowHeightInput.value = "";
		if (columnWidthInput) columnWidthInput.value = "";
		return;
	}

	const grid = templateState.grid;

	try {
		const rows = JSON.parse(
			grid.dataset.rowsJson || grid.dataset.rows || "[]"
		);

		const columns = JSON.parse(
			grid.dataset.columnsJson || grid.dataset.columns || "[]"
		);

		const rowNumber = Number(cell.dataset.row) + 1;
		const columnNumber = Number(cell.dataset.column) + 1;

		const row = rows.find(item => item.rowNumber === rowNumber);

		const column = columns.find(item =>
			item.rowNumber === rowNumber &&
			item.columnNumber === columnNumber
		);

		if (rowHeightInput) {
			rowHeightInput.value = row?.height ?? "";
		}

		if (rowHeightUnit) {
			rowHeightUnit.value =
				row?.heightUnit && row.heightUnit !== "auto"
					? row.heightUnit
					: "px";
		}

		if (columnWidthInput) {
			columnWidthInput.value = column?.width ?? "";
		}

		if (columnWidthUnit) {
			columnWidthUnit.value =
				column?.widthUnit && column.widthUnit !== "auto"
					? column.widthUnit
					: "fr";
		}

	} catch (error) {
		console.error("行高・列幅の復元に失敗しました。", error);
	}
}

/**
 * 選択セルの種類に応じて内容編集欄を表示する。
 */
function restoreSelectedCellContent(cell) {
	const editor = document.getElementById("cellContentEditor");
	const textEditor = document.getElementById("cellTextEditor");
	const variableEditor = document.getElementById("cellVariableEditor");
	const textInput = document.getElementById("cellTextContent");
	const variableInput = document.getElementById("cellVariableName");

	if (!editor || !textEditor || !variableEditor) {
		return;
	}

	editor.hidden = true;
	textEditor.hidden = true;
	variableEditor.hidden = true;

	if (!cell) {
		return;
	}

	if (cell.dataset.cellType === "TEXT") {
		textEditor.hidden = false;
		editor.hidden = false;

		textInput.value =
			cell.dataset.cellContent ?? cell.textContent;

	} else if (cell.dataset.cellType === "VARIABLE") {
		variableEditor.hidden = false;
		editor.hidden = false;

		variableInput.value =
			cell.textContent.replace(/^\{\{|\}\}$/g, "").trim();
	}
}

/**
 * セル選択を切り替える。
 *
 * 1回目のクリックで開始セルを指定し、
 * 2回目のクリックで終了セルを指定して矩形選択する。
 *
 * 3回目以降は新しい矩形選択を開始する。
 *
 * @param {HTMLElement} cell 選択対象セル
 */
export function selectCell(cell, event = null) {

	if (!cell || !templateState.grid) {
		return;
	}

	const isTouchInput = event?.pointerType === "touch"
		|| (event?.pointerType == null
			&& navigator.maxTouchPoints > 0
			&& event?.detail > 0);

	// 既存の選択装飾を解除する。
	templateState.grid
		.querySelectorAll(".template-cell.selected")
		.forEach(selected => selected.classList.remove("selected"));

	if (isTouchInput) {
		selectionStartCell = null;

		const selectedIndex = templateState.selectedCells.indexOf(cell);

		if (selectedIndex >= 0) {
			templateState.selectedCells =
				templateState.selectedCells.filter(selected => selected !== cell);
		} else {
			templateState.selectedCells = [
				...templateState.selectedCells,
				cell
			];
		}
	} else if (!selectionStartCell) {
		selectionStartCell = cell;
		templateState.selectedCells = [cell];
	} else {
		const startRow = Number(selectionStartCell.dataset.row);
		const startColumn = Number(selectionStartCell.dataset.column);
		const endRow = Number(cell.dataset.row);
		const endColumn = Number(cell.dataset.column);

		const minRow = Math.min(startRow, endRow);
		const maxRow = Math.max(startRow, endRow);
		const minColumn = Math.min(startColumn, endColumn);
		const maxColumn = Math.max(startColumn, endColumn);

		templateState.selectedCells = Array.from(
			templateState.grid.querySelectorAll(".template-cell")
		).filter(target => {
			const row = Number(target.dataset.row);
			const column = Number(target.dataset.column);

			return row >= minRow
				&& row <= maxRow
				&& column >= minColumn
				&& column <= maxColumn;
		});

		selectionStartCell = null;
	}

	templateState.selectedCells.forEach(selected => {
		selected.classList.add("selected");
	});

	if (isTouchInput && !templateState.selectedCells.includes(cell)) {
		templateState.selectedCell =
			templateState.selectedCells[
			templateState.selectedCells.length - 1
			] ?? null;
	} else {
		templateState.selectedCell = cell;
	}

	restoreCellStyle(templateState.selectedCell);
	restoreSelectedCellSize(templateState.selectedCell);
	restoreSelectedCellContent(templateState.selectedCell);
}
