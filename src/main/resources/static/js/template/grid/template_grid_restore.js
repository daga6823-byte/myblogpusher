/**
 * template_grid_restore.js
 *
 * グリッドの復元を担当する。
 *
 * Thymeleafから渡された行・列・セルの情報を読み込み、
 * グリッドの行列定義、登録済みセル、DB未登録の空きセルを再生成する。
 */

import { templateState } from "../template_state.js";
import { createCellFromData } from "./template_grid_cell_render.js";
import { createGridResizeHandles } from "./template_grid_resize_handles.js";

/**
 * テンプレートグリッドを復元する。
 *
 * 行ごとに独立した列グリッドを生成する。
 * 複数行にまたがる結合セルは親グリッド上に配置する。
 */
export function restoreGrid(options = null) {
	const isPreview = options !== null;
	const grid = isPreview ? options.grid : templateState.grid;

	if (!grid) {
		throw new Error("グリッドが見つかりません。");
	}

	const rows = isPreview
		? options.rows
		: JSON.parse(grid.dataset.rowsJson || grid.dataset.rows || "[]");

	const columns = isPreview
		? options.columns
		: JSON.parse(grid.dataset.columnsJson || grid.dataset.columns || "[]");

	const cells = isPreview
		? options.cells
		: JSON.parse(grid.dataset.cellsJson || grid.dataset.cells || "[]");

	if (!isPreview) {
		templateState.rowCount = rows.length;
		templateState.columnCountsByRow = {};

		columns.forEach(column => {
			const rowNumber = Number(column.rowNumber);

			templateState.columnCountsByRow[rowNumber] =
				(templateState.columnCountsByRow[rowNumber] ?? 0) + 1;
		});

		templateState.columnCount = Math.max(
			0,
			...Object.values(templateState.columnCountsByRow)
		);

		templateState.selectedCell = null;
		templateState.selectedCells = [];
	}

	grid.replaceChildren();

	if (rows.length === 0) {
		return;
	}

	const PREVIEW_SCALE = 5;

	const getTrackSize = (value, unit) => {

		if (unit === "auto") {
			return "auto";
		}

		const scale = isPreview ? 1 : PREVIEW_SCALE;
		const actualUnit = unit ?? "fr";
		const numericValue = Number(value ?? 1);

		// 比率指定はそのまま。固定寸法だけ編集画面で5倍にする。
		if (actualUnit === "%" || actualUnit === "fr") {
			return `${numericValue}${actualUnit}`;
		}

		return `${numericValue * scale}${actualUnit}`;
	};

	const columnsByRow = new Map();

	columns.forEach(column => {
		const rowNumber = Number(column.rowNumber);

		if (!columnsByRow.has(rowNumber)) {
			columnsByRow.set(rowNumber, []);
		}

		columnsByRow.get(rowNumber).push(column);
	});

	rows.forEach((row, index) => {
		const rowNumber = Number(row.rowNumber ?? index + 1);
		const rowColumns = columnsByRow.get(rowNumber) ?? [];

		rowColumns.sort(
			(a, b) => Number(a.columnNumber) - Number(b.columnNumber)
		);
	});

	const rowHeights = rows.map(row => {
		return getTrackSize(
			row.height ?? "auto",
			row.heightUnit ?? "auto"
		);
	});

	grid.style.display = "grid";
	grid.style.position = "relative";
	grid.style.gridTemplateColumns = "max-content";
	grid.style.gridTemplateRows = rowHeights.join(" ");
	grid.style.width = "fit-content";
	grid.style.height = "fit-content";

	// 行ごとに独立した列グリッドを生成する。
	const rowGrids = new Map();

	rows.forEach((row, index) => {
		const rowNumber = Number(row.rowNumber ?? index + 1);
		const rowColumns = columnsByRow.get(rowNumber) ?? [];

		const rowGrid = document.createElement("div");

		rowGrid.className = "template-grid-row";

		rowGrid.dataset.rowNumber = rowNumber;
		rowGrid.dataset.rowIndex = index + 1;
		rowGrid.style.display = "grid";
		rowGrid.style.gridTemplateColumns = rowColumns.map(column => {
			return getTrackSize(
				column.width,
				column.widthUnit
			);
		}).join(" ");
		rowGrid.style.gridColumn = "1";
		rowGrid.style.gridRow = String(index + 1);
		rowGrid.style.minWidth = "0";

		grid.appendChild(rowGrid);
		rowGrids.set(rowNumber, rowGrid);
	});

	// 通常セルを各行のグリッドに配置する。
	cells
		.filter(cellData => Number(cellData.rowSpan ?? 1) === 1)
		.forEach(cellData => {
			const rowNumber = Number(cellData.rowNumber);
			const rowGrid = rowGrids.get(rowNumber);

			if (!rowGrid) {
				return;
			}

			const cell = createCellFromData(cellData, !isPreview);

			cell.style.gridRow = "1";
			cell.style.gridColumn =
				`${cellData.columnNumber} / span ${cellData.columnSpan ?? 1}`;

			rowGrid.appendChild(cell);
		});

	// 行をまたぐ結合セルを親グリッド上に配置する。
	const mergedCells = cells.filter(
		cellData => Number(cellData.rowSpan ?? 1) > 1
	);

	mergedCells.forEach(cellData => {
		const rowNumber = Number(cellData.rowNumber);
		const columnNumber = Number(cellData.columnNumber);
		const rowSpan = Number(cellData.rowSpan ?? 1);
		const columnSpan = Number(cellData.columnSpan ?? 1);

		const rowGrid = rowGrids.get(rowNumber);

		if (!rowGrid) {
			return;
		}

		const computedColumns = getComputedStyle(rowGrid)
			.gridTemplateColumns
			.split(/\s+/)
			.map(parseFloat);

		const gridStyle = getComputedStyle(grid);

		const left = parseFloat(gridStyle.paddingLeft)

			+ computedColumns

				.slice(0, columnNumber - 1)

				.reduce((total, width) => total + width, 0);

		const width = computedColumns
			.slice(columnNumber - 1, columnNumber - 1 + columnSpan)
			.reduce((total, size) => total + size, 0);

		const rowIndex = rows.findIndex(

			(row, index) => Number(row.rowNumber ?? index + 1) === rowNumber

		);

		if (rowIndex < 0) {

			return;

		}

		const computedRows = getComputedStyle(grid)

			.gridTemplateRows

			.split(/\s+/)

			.map(parseFloat);

		const top = parseFloat(gridStyle.paddingTop)

			+ computedRows

				.slice(0, rowIndex)

				.reduce((total, height) => total + height, 0);

		const height = computedRows
			.slice(rowIndex, rowIndex + rowSpan)
			.reduce((total, size) => total + size, 0);

		const cell = createCellFromData(cellData, !isPreview);

		cell.style.position = "absolute";
		cell.style.left = `${left}px`;
		cell.style.top = `${top}px`;
		cell.style.width = `${width}px`;
		cell.style.height = `${height}px`;
		cell.style.gridRow = "auto";
		cell.style.gridColumn = "auto";

		grid.appendChild(cell);
	});

	if (!isPreview) {
		createGridResizeHandles();
	}
}
