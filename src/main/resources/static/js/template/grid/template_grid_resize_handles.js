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
    const gridRect = grid.getBoundingClientRect();

    // 行ハンドルを先に配置する。
    const rowHandleLeft = grid.scrollLeft;

    rowGrids.forEach((rowGrid, index) => {
        if (index >= rowGrids.length - 1) {
            return;
        }

        const rowRect = rowGrid.getBoundingClientRect();
        const topOffset =
            rowRect.bottom - gridRect.top + grid.scrollTop;

        createResizeHandle(
            "row",
            index,
            null,
            null,
            rowHandleLeft,
            topOffset,
            0
        );
    });

    if (rowGrids.length > 0) {
        const firstRowRect = rowGrids[0].getBoundingClientRect();
        const lastRowRect =
            rowGrids[rowGrids.length - 1].getBoundingClientRect();

        createResizeHandle(
            "row",
            0,
            "start",
            null,
            rowHandleLeft,
            firstRowRect.top - gridRect.top + grid.scrollTop,
            0
        );

        createResizeHandle(
            "row",
            rowGrids.length - 1,
            "end",
            null,
            rowHandleLeft,
            lastRowRect.bottom - gridRect.top + grid.scrollTop,
            0
        );
    }

    // 各行の列境界にハンドルを配置する。
    rowGrids.forEach(rowGrid => {
        const rowNumber = Number(rowGrid.dataset.rowNumber);
        const sizes = getGridTrackSizes(rowNumber);
        const rowRect = rowGrid.getBoundingClientRect();

        const leftOffset =
            rowRect.left - gridRect.left + grid.scrollLeft;
        const topOffset =
            rowRect.top - gridRect.top + grid.scrollTop;

        let position = leftOffset;

        sizes.columns.forEach((width, index) => {
            position += width;

            if (index < sizes.columns.length - 1) {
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
    const rowGrids = [
        ...grid.querySelectorAll(":scope > .template-grid-row")
    ];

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

        if (edge === "end") {
            left += sizes.columns.reduce(
                (total, width) => total + width,
                0
            );
        } else if (edge !== "start") {
            left += sizes.columns
                .slice(0, index + 1)
                .reduce((total, width) => total + width, 0);
        }

        handle.style.left = `${left - 5}px`;
        handle.style.top =
            `${rowRect.top - gridRect.top + grid.scrollTop}px`;
        handle.style.height = `${rowRect.height}px`;
    });

    grid.querySelectorAll(".row-resize-handle").forEach(handle => {
        const index = Number(handle.dataset.resizeIndex);
        const edge = handle.dataset.resizeEdge || null;

        const rowGrid = edge === "start"
            ? rowGrids[0]
            : edge === "end"
                ? rowGrids[rowGrids.length - 1]
                : rowGrids[index];

        if (!rowGrid) {
            return;
        }

        const rowRect = rowGrid.getBoundingClientRect();
        const boundary = edge === "start"
            ? rowRect.top
            : rowRect.bottom;
        const top =
            boundary - gridRect.top + grid.scrollTop;

        handle.style.left = `${grid.scrollLeft}px`;
        handle.style.top = `${top - 5}px`;
        handle.style.width = `${grid.offsetWidth}px`;
    });
}