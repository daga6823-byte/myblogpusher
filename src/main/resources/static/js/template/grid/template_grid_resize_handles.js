
/**
 * template_grid_resize_handles.js
 *
 * 行ごとの列境界と、グリッド全体の行境界に
 * リサイズハンドルを配置する。
 */
import { templateState } from "../template_state.js";
import { getGridTrackSizes } from "./template_grid_tracks.js";
import { startGridResize } from "./template_grid_resize.js";

/**
 * リサイズハンドルを生成する。
 */
export function createGridResizeHandles() {
	const grid = templateState.grid;

	if (!grid) {
		throw new Error("グリッドが見つかりません。");
	}

	grid.style.position = "relative";

	grid.querySelectorAll(".template-resize-handle").forEach(handle => {
		handle.remove();
	});

	const rowGrids = [
		...grid.querySelectorAll(":scope > .template-grid-row")
	];

	// 各行の列境界にハンドルを配置する。
	rowGrids.forEach(rowGrid => {
		const rowNumber = Number(rowGrid.dataset.rowNumber);
		const sizes = getGridTrackSizes(rowNumber);
		const rowRect = rowGrid.getBoundingClientRect();
		const gridRect = grid.getBoundingClientRect();

		const leftOffset =
			rowRect.left - gridRect.left + grid.scrollLeft;

		const topOffset =
			rowRect.top - gridRect.top + grid.scrollTop;

		let position = leftOffset;

		sizes.columns.forEach((width, index) => {
			position += width;

			const isLast = index === sizes.columns.length - 1;

			if (!isLast) {
				createResizeHandle(
					"column",
					index,
					null,
					rowNumber,
					position,
					topOffset,
					rowRect.height
				);
			}
		});

		if (sizes.columns.length > 0) {
			createResizeHandle(
				"column",
				0,
				"start",
				rowNumber,
				leftOffset,
				topOffset,
				rowRect.height
			);

			createResizeHandle(
				"column",
				sizes.columns.length - 1,
				"end",
				rowNumber,
				leftOffset + sizes.columns.reduce(
					(total, width) => total + width,
					0
				),
				topOffset,
				rowRect.height
			);
		}
	});

	// 行境界のハンドルは親グリッドに配置する。
	const sizes = getGridTrackSizes();
	const leftOffset = grid.scrollLeft;

	let topOffset =
		(parseFloat(getComputedStyle(grid).paddingTop) || 0);

	sizes.rows.forEach((height, index) => {
		topOffset += height;

		const isLast = index === sizes.rows.length - 1;

		if (!isLast) {
			createResizeHandle(
				"row",
				index,
				null,
				null,
				leftOffset,
				topOffset,
				0
			);
		}
	});

	if (sizes.rows.length > 0) {
		createResizeHandle(
			"row",
			0,
			"start",
			null,
			leftOffset,
			parseFloat(getComputedStyle(grid).paddingTop) || 0,
			0
		);

		createResizeHandle(
			"row",
			sizes.rows.length - 1,
			"end",
			null,
			leftOffset,
			topOffset,
			0
		);
	}
}

/**
 * リサイズハンドルを1つ生成する。
 */
function createResizeHandle(
	type,
	index,
	edge,
	rowNumber,
	left,
	top,
	height
) {
	const handle = document.createElement("div");

	handle.className =
		`template-resize-handle ${type}-resize-handle`;

	handle.dataset.resizeType = type;
	handle.dataset.resizeIndex = index;

	if (edge !== null) {
		handle.dataset.resizeEdge = edge;
	}

	if (rowNumber !== null) {
		handle.dataset.rowNumber = rowNumber;
	}

	handle.style.position = "absolute";

	if (type === "column") {
		handle.style.left = `${left - 5}px`;
		handle.style.top = `${top}px`;
		handle.style.height = `${height}px`;
	} else {
		handle.style.left = `${left}px`;
		handle.style.top = `${top - 5}px`;
		handle.style.width = `${templateState.grid.offsetWidth}px`;
	}

	handle.addEventListener("pointerdown", event => {
		startGridResize(event, updateGridResizeHandlePositions);
	});

	templateState.grid.appendChild(handle);

	return handle;
}

/**
 * リサイズ後にハンドルの位置を更新する。
 */
export function updateGridResizeHandlePositions() {
	const grid = templateState.grid;

	if (!grid) {
		return;
	}

	const gridRect = grid.getBoundingClientRect();

	grid.querySelectorAll(".column-resize-handle").forEach(handle => {
		const rowNumber = Number(handle.dataset.rowNumber);
		const index = Number(handle.dataset.resizeIndex);
		const edge = handle.dataset.resizeEdge || null;

		const rowGrid = grid.querySelector(
			`.template-grid-row[data-row-number="${rowNumber}"]`
		);

		if (!rowGrid) {
			return;
		}

		const sizes = getGridTrackSizes(rowNumber);
		const rowRect = rowGrid.getBoundingClientRect();

		let left = rowRect.left - gridRect.left + grid.scrollLeft;

		if (edge === "start") {
			// 左端
		} else if (edge === "end") {
			left += sizes.columns.reduce(
				(total, width) => total + width,
				0
			);
		} else {
			left += sizes.columns
				.slice(0, index + 1)
				.reduce((total, width) => total + width, 0);
		}

		handle.style.left = `${left - 5}px`;
		handle.style.top =
			`${rowRect.top - gridRect.top + grid.scrollTop}px`;
		handle.style.height = `${rowRect.height}px`;
	});

	const rowSizes = getGridTrackSizes().rows;

	let top = parseFloat(getComputedStyle(grid).paddingTop) || 0;

	grid.querySelectorAll(".row-resize-handle").forEach(handle => {
		const index = Number(handle.dataset.resizeIndex);
		const edge = handle.dataset.resizeEdge || null;

		if (edge === "start") {
			top = parseFloat(getComputedStyle(grid).paddingTop) || 0;
		} else if (edge === "end") {
			top = (parseFloat(getComputedStyle(grid).paddingTop) || 0)
				+ rowSizes.reduce((total, height) => total + height, 0);
		} else {
			top = (parseFloat(getComputedStyle(grid).paddingTop) || 0)
				+ rowSizes.slice(0, index + 1)
					.reduce((total, height) => total + height, 0);
		}

		handle.style.left = `${grid.scrollLeft}px`;

		handle.style.top = `${top - 5}px`;

		handle.style.width = `${grid.offsetWidth}px`;
	});
}
