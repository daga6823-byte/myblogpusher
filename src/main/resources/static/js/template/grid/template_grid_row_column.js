/**
 * template_grid_row_column.js
 *
 * グリッドの行・列の追加と削除を担当する。
 *
  * 行は選択セルの下（未選択時は末尾）、列は選択セルが属する行の末尾へ追加する。
 * 削除は選択セルが属する行・列を対象とする。
 * 処理後は callLayoutApi の第3引数(true)により画面を再読み込みする。
 */
import { templateState } from "../template_state.js";
import { callLayoutApi } from "../template_api.js";

/**
 * 選択範囲の下に行を挿入する。
 */
export async function addRow() {
	const selectedCells = templateState.selectedCells;

	if (!selectedCells.length) {
		alert("行を追加する位置のセルを選択してください。");
		return;
	}

	const bottomRow = Math.max(
		...selectedCells.map(cell =>
			Number(cell.dataset.row)
			+ Number(cell.dataset.rowSpan ?? 1)
		)
	);
	const rowNumber = bottomRow + 1;

	try {
		await callLayoutApi(
			"/template/api/layout/row/insert",
			{ rowNumber },
			true
		);
	} catch (error) {
		alert(error.message);
	}
}

/**
 * 選択セルが属する行の最後に新しい列を追加する。
 */
export async function addColumn() {
	const selectedCell = templateState.selectedCell;

	if (!selectedCell) {
		alert("列を追加する行のセルを選択してください。");
		return;
	}

	const rowNumber = Number(selectedCell.dataset.row) + 1;
	const columnNumber =
		(templateState.columnCountsByRow[rowNumber] ?? 0) + 1;

	try {
		await callLayoutApi(
			"/template/api/layout/column/insert",
			{ rowNumber, columnNumber },
			true
		);
	} catch (error) {
		alert(error.message);
	}
}

/**
 * 選択行を削除する。
 */
export async function deleteRow() {
	const selectedCell = templateState.selectedCell;
	const selectedRowValue =
		document.getElementById("rowNumberSelector")?.value;

	const rowNumber = selectedRowValue
		? Number(selectedRowValue)
		: selectedCell
			? Number(selectedCell.dataset.row) + 1
			: null;

	if (!Number.isInteger(rowNumber) || rowNumber < 1) {
		alert("削除する行を選択してください。");
		return;
	}

	if (!confirm(`${rowNumber}行目を削除しますか？`)) {
		return;
	}

	try {
		await callLayoutApi(
			"/template/api/layout/row/delete",
			{ rowNumber },
			true
		);
	} catch (error) {
		alert(error.message);
	}
}

/**
 * 選択セルが属する列を削除する。
 */
export async function deleteColumn() {
	const selectedCell = templateState.selectedCell;

	if (!selectedCell) {
		alert("削除する列のセルを選択してください。");
		return;
	}

	const rowNumber = Number(selectedCell.dataset.row) + 1;
	const columnNumber = Number(selectedCell.dataset.column) + 1;
	const cellId = selectedCell.dataset.cellId;

	if (!cellId) {
		alert("選択セルの情報を取得できません。");
		return;
	}

	if (!confirm(`${rowNumber}行目の${columnNumber}列目を削除しますか？`)) {
		return;
	}

	try {
		await callLayoutApi(
			"/template/api/layout/column/delete",
			{ rowNumber, columnNumber, cellId },
			true
		);
	} catch (error) { alert(error.message); }
}