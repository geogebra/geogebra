/*
 * GeoGebra - Dynamic Mathematics for Everyone
 * Copyright (c) GeoGebra GmbH, Altenbergerstr. 69, 4040 Linz, Austria
 * https://www.geogebra.org
 *
 * This file is licensed by GeoGebra GmbH under the EUPL 1.2 licence and
 * may be used under the EUPL 1.2 in compatible projects (see Article 5
 * and the Appendix of EUPL 1.2 for details).
 * You may obtain a copy of the licence at:
 * https://interoperable-europe.ec.europa.eu/collection/eupl/eupl-text-eupl-12
 *
 * Note: The overall GeoGebra software package is free to use for
 * non-commercial purposes only.
 * See https://www.geogebra.org/license for full licensing details
 */

package org.geogebra.common.spreadsheet.core;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Objects;
import java.util.Optional;
import java.util.function.Predicate;
import java.util.stream.Collectors;
import java.util.stream.Stream;

import org.geogebra.common.gui.view.spreadsheet.DataImport;
import org.geogebra.common.kernel.statistics.Statistic;
import org.geogebra.common.spreadsheet.style.CellFormat;
import org.geogebra.common.spreadsheet.style.SpreadsheetStyling;
import org.geogebra.common.util.MouseCursor;
import org.geogebra.common.util.MulticastEvent;
import org.geogebra.common.util.StringUtil;
import org.geogebra.common.util.shape.Point;
import org.geogebra.common.util.shape.Rectangle;
import org.geogebra.common.util.shape.Size;
import org.geogebra.editor.share.controller.EditorState;
import org.geogebra.editor.share.controller.ExpressionReader;
import org.geogebra.editor.share.editor.MathFieldInternal;
import org.geogebra.editor.share.event.KeyEvent;
import org.geogebra.editor.share.input.KeyboardInputAdapter;
import org.geogebra.editor.share.serializer.ScreenReaderSerializer;
import org.geogebra.editor.share.tree.CharacterNode;
import org.geogebra.editor.share.tree.SequenceNode;
import org.geogebra.editor.share.util.JavaKeyCodes;
import org.jspecify.annotations.NonNull;
import org.jspecify.annotations.Nullable;

import com.google.j2objc.annotations.Weak;

/**
 * A container for tabular data, with support for selecting and editing the data.
 *
 * @apiNote This type is not designed to be thread-safe.
 * @param <T> Spreadsheet content data type (in the apps, this is {@code GeoElement}).
 */
public final class SpreadsheetController<T> {

	final SpreadsheetSelectionController selectionController = new SpreadsheetSelectionController();
	private final @NonNull TabularData<T> tabularData;
	private final @Nullable SpreadsheetStyling spreadsheetStyling;

	@Weak
	private @Nullable SpreadsheetControllerDelegate delegate;

	private @Nullable SpreadsheetControlsDelegate<T> controlsDelegate;
	private @Nullable SpreadsheetAccessibilityDelegate accessibilityDelegate;
	private @Nullable ExpressionReader expressionReader;
	private @Nullable SpreadsheetConstructionDelegate constructionDelegate;
	private @Nullable SelectionDelegate<T> selectionDelegate;
	private final @NonNull TableLayout layout;
	private final @NonNull ContextMenuBuilder contextMenuBuilder;

	// statistics
	private SpreadsheetStatisticsView.@Nullable Delegate statisticsViewDelegate;
	private @Nullable SpreadsheetStatistics spreadsheetStatistics;
	private @Nullable SpreadsheetStatisticsView<?> statisticsView;
	private @Nullable SpreadsheetReferences statisticsReferences;
	private SpreadsheetStatistics.@Nullable DataRange activeStatisticsDataRange;

	private Editor editor;
	private SpreadsheetReferences editorReferences;

	private @NonNull DragState dragState;
	private Rectangle viewport;
	private @Nullable ViewportAdjuster viewportAdjuster;
	private @Nullable UndoProvider undoProvider;
	private @Nullable SpreadsheetCellDescriptionBuilder cellDescriptionBuilder;
	private final @Nullable CellDragPasteHandler cellDragPasteHandler;
	private double lastPointerPositionX = -1;
	private double lastPointerPositionY = -1;
	private @Nullable CopyPasteCutTabularData copyPasteCut;
	private boolean autoscrollRow;
	private boolean autoscrollColumn;
	private @Nullable SpreadsheetCoords pendingEditorActivationCoords = null;

	private static final int DOT_CATCH_RADIUS = 18;
	private static final Predicate<CharacterNode> REFERENCE_CHARACTER =
			w -> (w.isCharacter() && !w.isWordBreak()) || ":".equals(w.getUnicodeString());

	/**
	 * @param tabularData underlying data for the spreadsheet
	 * @param spreadsheetStyling styling information provider
	 */
	public SpreadsheetController(
			@NonNull TabularData<T> tabularData, @Nullable SpreadsheetStyling spreadsheetStyling) {
		this.tabularData = tabularData;
		this.spreadsheetStyling = spreadsheetStyling;
		this.viewport = new Rectangle(0, 0, 0, 0);
		this.cellDragPasteHandler = tabularData.getCellDragPasteHandler();
		this.dragState = new DragState(MouseCursor.DEFAULT, -1, -1);
		layout = new TableLayout(tabularData.numberOfRows(), tabularData.numberOfColumns());
		contextMenuBuilder = new ContextMenuBuilder(this);
		selectionController.selectionsChanged.addListener(this::readSelectedCell);
	}

	// Delegates

	void setDelegate(@Nullable SpreadsheetControllerDelegate delegate) {
		this.delegate = delegate;
	}

	/**
	 * @param controlsDelegate The controls delegate.
	 */
	public void setControlsDelegate(@Nullable SpreadsheetControlsDelegate<T> controlsDelegate) {
		this.controlsDelegate = controlsDelegate;
		editor = null;
		initCopyPasteCut();
	}

	/**
	 * @param constructionDelegate {@link SpreadsheetConstructionDelegate}
	 */
	void setSpreadsheetConstructionDelegate(
			@Nullable SpreadsheetConstructionDelegate constructionDelegate) {
		this.constructionDelegate = constructionDelegate;
		this.contextMenuBuilder.setSpreadsheetConstructionDelegate(constructionDelegate);
	}

	void showProperties(int row, int col) {
		T object = tabularData.contentAt(row, col);
		if (object != null && controlsDelegate != null) {
			controlsDelegate.showProperties(List.of(object));
		}
	}

	/**
	 * @return Whether the properties entry should be shown in the context menu.
	 */
	boolean canShowProperties() {
		return controlsDelegate == null || controlsDelegate.canShowProperties();
	}

	/**
	 * @param viewportAdjusterDelegate The viewport adjuster delegate.
	 */
	void setViewportAdjustmentHandler(@Nullable ViewportAdjusterDelegate viewportAdjusterDelegate) {
		this.viewportAdjuster = viewportAdjusterDelegate != null
				? new ViewportAdjuster(getLayout(), viewportAdjusterDelegate)
				: null;
	}

	void setStatisticsDelegate(
			SpreadsheetStatisticsView.@Nullable Delegate statisticsViewDelegate,
			@Nullable SpreadsheetStatistics spreadsheetStatistics) {
		this.statisticsViewDelegate = statisticsViewDelegate;
		this.spreadsheetStatistics = spreadsheetStatistics;
		this.contextMenuBuilder.setSpreadsheetStatisticsDelegate(this.statisticsViewDelegate);
	}

	void setSelectionDelegate(SelectionDelegate<T> selectionDelegate) {
		this.selectionDelegate = selectionDelegate;
	}

	/**
	 * @param undoProvider The undo provider.
	 */
	public void setUndoProvider(@Nullable UndoProvider undoProvider) {
		this.undoProvider = undoProvider;
	}

	/**
	 * @param accessibilityDelegate Delegate for accessibility announcements
	 */
	public void setAccessibilityDelegate(
			@Nullable SpreadsheetAccessibilityDelegate accessibilityDelegate) {
		this.accessibilityDelegate = accessibilityDelegate;
	}

	/**
	 * @param cellDescriptionBuilder {@link SpreadsheetCellDescriptionBuilder}
	 */
	public void setCellDescriptionBuilder(
			@Nullable SpreadsheetCellDescriptionBuilder cellDescriptionBuilder) {
		this.cellDescriptionBuilder = cellDescriptionBuilder;
	}

	/**
	 * @param expressionReader ExpressionReader for screen reader serialization of editor content
	 */
	public void setExpressionReader(@Nullable ExpressionReader expressionReader) {
		this.expressionReader = expressionReader;
	}

	private void notifyRepaintNeeded() {
		if (delegate != null) {
			delegate.repaintNeeded();
		}
	}

	private void notifyCellSizesChanged(@NonNull CellSizes cellSizes) {
		if (delegate != null) {
			delegate.cellSizesChanged(cellSizes);
		}
	}

	// Tabular data

	Object contentAt(int row, int column) {
		return tabularData.contentAt(row, column);
	}

	/**
	 * Inserts a row at a given index.
	 * @param row Index of where to insert the row
	 * @param below Whether the row is being inserted below the currently selected row
	 */
	void insertRowAt(int row, boolean below) {
		tabularData.insertRowAt(row); // this also updates the SpreadsheetSettings
		Selection lastSelection = selectionController.getLastSelection();
		if (below && lastSelection != null) {
			selectionController.setSelection(
					lastSelection.getNextCellForMoveDown(tabularData.numberOfRows()));
		}
		layout.setNumberOfRows(tabularData.numberOfRows());
		layout.resizeRemainingRowsDescending(below ? row - 1 : row, tabularData.numberOfRows());
		if (spreadsheetStyling != null) {
			spreadsheetStyling.shiftFormat(row, 1, Direction.Down);
		}
		onLayoutChange();
	}

	private void insertRowBottom() {
		tabularData.insertRowAt(tabularData.numberOfRows());
		updateLayout(tabularData.numberOfColumns(), tabularData.numberOfRows() - 1);
	}

	/**
	 * Inserts a column at a given index
	 * @param column Index of where to insert the column
	 * @param right Whether the column is being inserted right of the currently selected column
	 */
	void insertColumnAt(int column, boolean right) {
		tabularData.insertColumnAt(column);
		Selection lastSelection = selectionController.getLastSelection();
		if (right && lastSelection != null) {
			selectionController.setSelection(
					lastSelection.getNextCellForMoveRight(tabularData.numberOfColumns()));
		}
		layout.setNumberOfColumns(tabularData.numberOfColumns());
		layout.resizeRemainingColumnsDescending(
				right ? column - 1 : column, tabularData.numberOfColumns());
		if (spreadsheetStyling != null) {
			spreadsheetStyling.shiftFormat(column, 1, Direction.Right);
		}
		onLayoutChange();
	}

	private void insertColumnRight() {
		tabularData.insertColumnAt(tabularData.numberOfColumns());
		updateLayout(tabularData.numberOfColumns() - 1, tabularData.numberOfRows());
	}

	/**
	 * Deletes a row at the given index<br/>
	 * <b>In case there are multiple selections present, deletes all rows where a cell
	 * is selected</b>
	 * @param row Row index
	 */
	void deleteRowAt(int row) {
		if (!selectionController.hasSelection() || selectionController.isOnlyRowSelected(row)) {
			deleteRowAndResizeRemainingRows(row);
		} else {
			deleteRowsForMultiCellSelection();
		}
		layout.setNumberOfRows(tabularData.numberOfRows());
		onLayoutChange();
	}

	/**
	 * <b>Important note - only delete rows in descending order (bottom to top)</b><br/>
	 * Deletes a row at given index and resizes the remaining rows in ascending order
	 * @param row Row index
	 */
	private void deleteRowAndResizeRemainingRows(int row) {
		tabularData.deleteRowAt(row);
		layout.resizeRemainingRowsAscending(row, tabularData.numberOfRows());
		if (spreadsheetStyling != null) {
			spreadsheetStyling.shiftFormat(row + 1, 1, Direction.Up);
		}
	}

	private void deleteRowsForMultiCellSelection() {
		List<Integer> allRowIndexes = selectionController.getAllRowIndexes();
		allRowIndexes.sort(Collections.reverseOrder());
		allRowIndexes.forEach(this::deleteRowAndResizeRemainingRows);
	}

	/**
	 * Deletes a column at the given index<br/>
	 * <b>In case there are multiple selections present, deletes all columns where a cell
	 * is selected</b>
	 * @param column Column index
	 */
	void deleteColumnAt(int column) {
		if (!selectionController.hasSelection() || selectionController.isOnlyColumnSelected(column)) {
			deleteColumnAndResizeRemainingColumns(column);
		} else {
			deleteColumnsForMulticellSelection();
		}
		layout.setNumberOfColumns(tabularData.numberOfColumns());
		onLayoutChange();
	}

	/**
	 * <b>Important note - only delete columns in descending order (right to left)</b><br/>
	 * Deletes a column at given index and resizes the remaining columns in ascending order
	 * @param column Column index
	 */
	private void deleteColumnAndResizeRemainingColumns(int column) {
		tabularData.deleteColumnAt(column);
		layout.resizeRemainingColumnsAscending(column, tabularData.numberOfColumns());
		if (spreadsheetStyling != null) {
			spreadsheetStyling.shiftFormat(column + 1, 1, Direction.Left);
		}
	}

	private void deleteColumnsForMulticellSelection() {
		List<Integer> allColumnIndexes = selectionController.getAllColumnIndexes();
		allColumnIndexes.sort(Collections.reverseOrder());
		allColumnIndexes.stream().forEach(this::deleteColumnAndResizeRemainingColumns);
	}

	private void deleteSelectedCells() {
		int fromRow = selectionController.getUppermostSelectedRowIndex();
		int fromCol = selectionController.getLeftmostSelectedColumnIndex();
		getSelections().forEach(s -> {
			TabularRange validRange = intersectWithDataRange(s);
			validRange.forEach(tabularData::removeContentAt);
		});
		updateLayout(fromCol, fromRow);
	}

	// Call chain:
	// KernelTabularDataAdapter (on settings change)
	//   -> Spreadsheet.tabularDataDimensionsDidChange()
	//     -> SpreadsheetController.tabularDataDimensionsDidChange()
	void tabularDataDimensionsDidChange(SpreadsheetDimensions dimensions) {
		layout.dimensionsDidChange(dimensions);
		selectionController.trimSelectionToSize(layout.numberOfRows(), layout.numberOfColumns());
		notifyViewportAdjusterAboutSizeChange();
	}

	private void updateLayout(int fromColumn, int fromRow) {
		layout.setNumberOfColumns(tabularData.numberOfColumns());
		layout.setNumberOfRows(tabularData.numberOfRows());
		int clampedFromColumn = Math.max(0, fromColumn - 1);
		int clampedFromRow = Math.max(0, fromRow - 1);
		double w = layout.getWidth(clampedFromColumn);
		double h = layout.getHeight(clampedFromRow);
		layout.setWidthForColumns(w, clampedFromColumn, tabularData.numberOfColumns() - 1);
		layout.setHeightForRows(h, clampedFromRow, tabularData.numberOfRows() - 1);
		onLayoutChange();
	}

	private void onLayoutChange() {
		// sync TableLayout -> SpreadsheetSettings
		notifyCellSizesChanged(
				new CellSizes(layout.getCustomColumnWidths(), layout.getCustomRowHeights()));
		selectionController.trimSelectionToSize(
				tabularData.numberOfRows(), tabularData.numberOfColumns());
		storeUndoInfo();
		notifyRepaintNeeded();
		notifyViewportAdjusterAboutSizeChange();
		adjustViewportIfNeeded();
	}

	void storeUndoInfo() {
		if (undoProvider != null) {
			undoProvider.storeUndoInfo();
		}
	}

	boolean hasError(int row, int column) {
		return tabularData.hasError(row, column);
	}

	/**
	 * Get the name of a column.
	 * @param column column index
	 * @return column name
	 */
	public @NonNull String getColumnName(int column) {
		return tabularData.getColumnName(column);
	}

	/**
	 * Get the name of a row.
	 * @param row row index
	 * @return row name
	 */
	public @NonNull String getRowName(int row) {
		return tabularData.getRowName(row);
	}

	// Viewport

	void setViewport(@NonNull Rectangle viewport) {
		this.viewport = viewport;
	}

	@NonNull Rectangle getViewport() {
		return viewport;
	}

	/**
	 * Adjusts the viewport if the selected cell or column is not fully visible
	 */
	private void adjustViewportIfNeeded() {
		if (viewportAdjuster == null) {
			return;
		}
		Selection lastSelection = getLastSelection();
		if (lastSelection != null
				&& (cellDragPasteHandler == null
						|| cellDragPasteHandler.getDragPasteDestinationRange() == null)) {
			scrollRangeIntoView(lastSelection.getRange());
		}
	}

	void scrollRangeIntoView(TabularRange range) {
		if (viewportAdjuster != null) {
			viewport =
					viewportAdjuster.adjustViewportIfNeeded(range.getToRow(), range.getToColumn(), viewport);
		}
	}

	private void notifyViewportAdjusterAboutSizeChange() {
		if (viewportAdjuster == null) {
			return;
		}
		viewportAdjuster.updateScrollPaneSize(
				new Size(layout.getTotalWidth(), layout.getTotalHeight()));
	}

	// Layout

	@NonNull TableLayout getLayout() {
		return layout;
	}

	/**
	 * Called when the spreadsheet view becomes visible.
	 */
	public void handleOnViewAppear() {
		if (selectionController.getLastSelection() == null) {
			selectionController.selectCell(0, 0, false, false);
		}
	}

	// Selection

	/**
	 * @param row row index
	 * @param extend whether to extend selection (SHIFT)
	 * @param addSelection whether to add a separate selection (CTRL)
	 */
	public void selectRow(int row, boolean extend, boolean addSelection) {
		selectionController.selectRow(row, extend, addSelection);
	}

	/**
	 * @param column column index
	 * @param extend whether to extend selection (SHIFT)
	 * @param addSelection whether to add a separate selection (CTRL)
	 */
	public void selectColumn(int column, boolean extend, boolean addSelection) {
		selectionController.selectColumn(column, extend, addSelection);
	}

	/**
	 * @param tabularRange Range that is to be selected
	 * @param extend Whether we want to extend the current selection (SHIFT)
	 * @param addSelection Whether we want to add the selection to the current selection (CTRL)
	 */
	public void select(@NonNull TabularRange tabularRange, boolean extend, boolean addSelection) {
		selectionController.select(new Selection(tabularRange), extend, addSelection);
	}

	/**
	 * Select all cells
	 */
	public void selectAll() {
		selectionController.selectAll();
	}

	void selectCell(int rowIndex, int columnIndex, boolean extend, boolean addSelection) {
		selectionController.selectCell(rowIndex, columnIndex, extend, addSelection);
	}

	// default visibility, same as Selection class
	@NonNull Stream<Selection> getSelections() {
		return selectionController.getSelections();
	}

	@Nullable Selection getLastSelection() {
		return selectionController.getLastSelection();
	}

	/**
	 * @return selections limited to data size
	 */
	@NonNull List<TabularRange> getVisibleSelections() {
		if (statisticsView != null && statisticsView.getFocusedDataRange() != null) {
			return List.of();
		}
		return getSelections().map(this::intersectWithDataRange).collect(Collectors.toList());
	}

	private @NonNull TabularRange intersectWithDataRange(@NonNull Selection selection) {
		return selection
				.getRange()
				.restrictInfiniteRangeTo(tabularData.numberOfRows(), tabularData.numberOfColumns());
	}

	boolean isSelected(int row, int column) {
		return selectionController.isSelected(row, column);
	}

	/**
	 * @return The "first" (upper left) cell in the last selection range, or null if there
	 * is no selection.
	 */
	@Nullable SpreadsheetCoords getLastSelectionUpperLeftCell() {
		List<TabularRange> visibleSelections = getVisibleSelections();
		if (visibleSelections.isEmpty()) {
			return null;
		}
		TabularRange range = visibleSelections.get(visibleSelections.size() - 1);
		return new SpreadsheetCoords(range.getFromRow(), range.getFromColumn());
	}

	/**
	 * Deselect all cells.
	 */
	public void clearSelection() {
		selectionController.clearSelections();
	}

	boolean isOnlyCellSelected(int row, int column) {
		return selectionController.isOnlyCellSelected(row, column);
	}

	boolean areAllCellsSelected() {
		return selectionController.areAllCellsSelected();
	}

	private void readSelectedCell(MulticastEvent.Void unused) {
		if (accessibilityDelegate == null
				|| cellDescriptionBuilder == null
				|| isEditorActive()
				|| !selectionController.isSingleCellSelected()) {
			return;
		}
		SpreadsheetCoords coords = getLastSelectionUpperLeftCell();
		if (coords != null) {
			accessibilityDelegate.readText(
					cellDescriptionBuilder.getCellDescription(coords.row, coords.column));
		}
	}

	private void readNoMoreCells() {
		if (accessibilityDelegate != null && cellDescriptionBuilder != null) {
			accessibilityDelegate.readText(cellDescriptionBuilder.getNoMoreCellsDescription());
		}
	}

	private void readCellEditorContent() {
		if (accessibilityDelegate != null && editor != null && cellDescriptionBuilder != null) {
			accessibilityDelegate.readText(
					cellDescriptionBuilder.getEditorDescription(editor.getEditorContent(expressionReader)));
		}
	}

	private int findRowOrHeader(double y) {
		return y < layout.getColumnHeaderHeight() ? -1 : layout.findRow(y + viewport.getMinY());
	}

	private int findColumnOrHeader(double x) {
		return x < layout.getRowHeaderWidth() ? -1 : layout.findColumn(x + viewport.getMinX());
	}

	private boolean isInvalidCellReferenceSelection(int row, int column) {
		return row < 0 || column < 0 || tabularData.contentAt(row, column) == null;
	}

	// Cell Editor

	private void showCellEditor(@Nullable SpreadsheetCoords coords, boolean editExistingContent) {
		if (coords == null) {
			return;
		}
		showCellEditor(coords.row, coords.column, editExistingContent);
	}

	private void showCellEditor(int row, int column, boolean editExistingContent) {
		if (controlsDelegate == null) {
			return; // cell editor not shown
		}
		if (editor == null) {
			editor = new Editor(controlsDelegate.getCellEditor());
		}
		editorReferences = null;
		editor.showAt(row, column, editExistingContent);
		readCellEditorContent();
		resetDragAction();
		updateTextMode();
	}

	private void showCellEditorAtSelection(boolean editExistingContent) {
		Selection last = getLastSelection();
		TabularRange range = last == null ? null : last.getRange();
		if (range != null) {
			showCellEditor(range.getFromRow(), range.getFromColumn(), editExistingContent);
		}
	}

	private void hideCellEditor() {
		if (isEditorActive()) {
			editor.hide();
		}
		editorReferences = null;
		if (controlsDelegate != null) {
			controlsDelegate.hideAutoCompleteSuggestions();
		}
	}

	private void resizeCellEditorToMatchCell() {
		if (!isEditorActive()) {
			return;
		}
		editor.updateBoundsToMatchCell();
		// draw new editor border
		notifyRepaintNeeded();
	}

	/**
	 * @return true if the cell editor is currently visible.
	 */
	public boolean isEditorActive() {
		return editor != null && editor.isVisible();
	}

	/**
	 * Saves the content of the editor and hides it afterwards.
	 */
	void saveContentAndHideCellEditor() {
		if (editor != null && editor.isVisible()) {
			commitInput();
			hideCellEditor();
		}
	}

	@Nullable Rectangle getEditorBounds() {
		return editor != null ? editor.bounds : null;
	}

	void scrollEditorIntoView() {
		if (viewportAdjuster != null && editor != null && editor.isVisible()) {
			viewport = viewportAdjuster.adjustViewportIfNeeded(editor.row, editor.column, viewport);
			editor.updateBoundsToMatchCell();
		}
	}

	private void commitInput() {
		if (editor == null || !isEditorActive()) {
			return;
		}
		editor.commitInput();
	}

	private void discardInput() {
		if (editor == null || !isEditorActive()) {
			return;
		}
		editor.discardInput();
	}

	private int getAlignment(int row, int column) {
		if (spreadsheetStyling != null) {
			Integer alignment = spreadsheetStyling.getAlignment(row, column);
			if (alignment != null) {
				return alignment;
			}
		}
		return tabularData.isTextContentAt(row, column)
				? CellFormat.ALIGN_LEFT
				: CellFormat.ALIGN_RIGHT;
	}

	// Editor cell/range references

	/**
	 * @return A (possibly empty) list of cell or cell range references in the editor, or
	 * {@code null} if the editor is currently not active.
	 */
	@Nullable SpreadsheetReferences getEditorReferences() {
		return editorReferences;
	}

	/**
	 * @return the statistics reference highlighting state, or {@code null} if no input is focused
	 */
	@Nullable SpreadsheetReferences getStatisticsReferences() {
		return statisticsReferences;
	}

	/**
	 * @return The current statistics view, or {@code null} if it is closed.
	 */
	@Nullable SpreadsheetStatisticsView<?> getStatisticsView() {
		return statisticsView;
	}

	/**
	 * @return A (possibly empty) list of cell or cell range references in the editor, or
	 * {@code null} if the editor is currently not active.
	 * @apiNote Non-private mostly for testability; use #getCurrentReferences() instead
	 */
	@Nullable List<SpreadsheetReference> getEditorCellReferences() {
		if (editor == null || !isEditorActive()) {
			return null;
		}

		MathFieldInternal mathField = editor.cellEditor.getMathField();
		String input = mathField.getText();
		if (!input.startsWith("=")) {
			return null;
		}
		ArrayList<String> characterSequences = new ArrayList<>();
		Predicate<CharacterNode> include = w -> w.isCharacter() || ":".equals(w.getUnicodeString());
		mathField.collectCharacterSequences(include, characterSequences);
		ArrayList<SpreadsheetReference> cellRanges = new ArrayList<>();
		for (String characterSequence : characterSequences) {
			SpreadsheetReference cellRange =
					SpreadsheetReferenceParsing.parseReference(characterSequence);
			if (cellRange != null) {
				cellRanges.add(cellRange);
			}
		}
		return cellRanges;
	}

	/**
	 * Returns the cell or range reference containing the (editor) cursor.
	 * @return A cell or range reference, or {@code null} if the cursor is currently not inside
	 * a cell reference (e.g., "A1") or range reference (e.g., "A1:A10").
	 * @apiNote Non-private mostly for testability; prefer getCachedReferences()
	 */
	@Nullable SpreadsheetReference getCurrentEditorCellReference() {
		if (editor == null || !isEditorActive()) {
			return null;
		}
		String candidate = editor.getCurrentCellRangeCandidate();
		if (candidate == null) {
			return null;
		}
		return SpreadsheetReferenceParsing.parseReference(candidate);
	}

	// Mouse events

	/**
	 * @param x x-coordinate relative to viewport
	 * @param y y-coordinate relative to viewport
	 * @param modifiers event modifiers
	 */
	public void handlePointerDown(double x, double y, @NonNull Modifiers modifiers) {
		pendingEditorActivationCoords = null;
		activeStatisticsDataRange = null;
		if (controlsDelegate != null) {
			controlsDelegate.hideContextMenu();
			controlsDelegate.hideAutoCompleteSuggestions();
		}
		dragState = getDragAction(x, y);
		if (modifiers.shift) {
			setDragStartLocationFromSelection();
		}
		if (dragState.cursor == MouseCursor.DRAG_DOT) {
			Selection lastSelection = getLastSelection();
			if (lastSelection != null && cellDragPasteHandler != null) {
				cellDragPasteHandler.setRangeToCopy(lastSelection.getRange());
			}
		}
		if (dragState.isModifyingOperation()) {
			return;
		}
		int column = findColumnOrHeader(x);
		int row = findRowOrHeader(y);
		if (isEditorActive()
				&& (!editor.isComputedCell() || isInvalidCellReferenceSelection(row, column))) {
			saveContentAndHideCellEditor();
		}
		if (viewportAdjuster != null) {
			viewport = viewportAdjuster.adjustViewportIfNeeded(row, column, viewport);
		}

		if (modifiers.secondaryButton && controlsDelegate != null) {
			if (isSelected(row, column) && shouldKeepSelectionForContextMenu()) {
				// clicked inside selection: don't reset selection and show menu
				showContextMenuForSelection(x, y);
				return;
			}
			// clicked outside of selection: update selection to handle shift
			updateCellSelection(row, column, modifiers);
			showContextMenuForSelection(x, y);
			return;
		}
		if (tabularData.handleMouseDown(row, column)) {
			return;
		}
		if (!modifiers.ctrlOrCmd
				&& !modifiers.shift
				&& !modifiers.secondaryButton
				&& row >= 0
				&& column >= 0) {
			if (statisticsView != null) {
				activeStatisticsDataRange = statisticsView.getFocusedDataRange();
			}
			if (selectionController.isOnlyCellSelected(row, column)
					&& activeStatisticsDataRange == null) {
				pendingEditorActivationCoords = new SpreadsheetCoords(row, column);
				return;
			}
		}
		updateCellSelection(row, column, modifiers);
		updateStatisticsRangeSelection();
	}

	private void showContextMenuForSelection(double x, double y) {
		showContextMenu(
				x,
				y,
				selectionController.getUppermostSelectedRowIndex(),
				selectionController.getBottommostSelectedRowIndex(),
				selectionController.getLeftmostSelectedColumnIndex(),
				selectionController.getRightmostSelectedColumnIndex());
	}

	private void updateCellSelection(int row, int column, Modifiers modifiers) {
		if (!modifiers.ctrlOrCmd && !modifiers.shift && selectionController.hasSelection()) {
			selectionController.clearSelections();
		}

		if (row == -1 && column == -1) { // Select all
			selectAll();
		} else if (column == -1) { // Select row
			selectRow(row, modifiers.shift, modifiers.ctrlOrCmd);
		} else if (row == -1) { // Select column
			selectColumn(column, modifiers.shift, modifiers.ctrlOrCmd);
		} else { // Select cell
			select(TabularRange.range(row, row, column, column), modifiers.shift, modifiers.ctrlOrCmd);
		}
	}

	/**
	 * @param x event x-coordinate in pixels
	 * @param y event y-coordinate in pixels
	 * @param modifiers alt/ctrl/shift
	 */
	public void handlePointerMove(double x, double y, Modifiers modifiers) {
		lastPointerPositionX = x;
		lastPointerPositionY = y;
		autoscrollColumn = autoscrollRow = false;
		if (pendingEditorActivationCoords != null
				&& !pendingEditorActivationCoords.equals(cellCoords(x, y))) {
			pendingEditorActivationCoords = null;
		}
		switch (dragState.cursor) {
			case RESIZE_X:
				// only handle the dragged column here, the rest of selection on pointer up
				// otherwise left border of dragged column could move, causing feedback loop
				resizeColumn(x);
				return;
			case RESIZE_Y:
				resizeRow(y);
				return;
			case DRAG_DOT:
				setDestinationForDragPaste(x, y);
				return;
			default:
				extendSelectionByDrag(x, y, modifiers.ctrlOrCmd, false);
		}
	}

	/**
	 * @param x x-coordinate relative to viewport
	 * @param y y-coordinate relative to viewport
	 * @param modifiers event modifiers
	 */
	public void handlePointerUp(double x, double y, Modifiers modifiers) {
		boolean shouldOpenEditor = dragState.cursor == MouseCursor.DEFAULT
				&& pendingEditorActivationCoords != null
				&& pendingEditorActivationCoords.equals(cellCoords(x, y))
				&& selectionController.isOnlyCellSelected(pendingEditorActivationCoords);
		switch (dragState.cursor) {
			case RESIZE_X:
				if (isSelected(-1, dragState.startColumn)) {
					resizeAllSelectedColumns(x);
				}
				onLayoutChange();
				break;
			case RESIZE_Y:
				if (isSelected(dragState.startRow, -1)) {
					resizeAllSelectedRows(y);
				}
				onLayoutChange();
				break;
			case DEFAULT:
				extendSelectionByDrag(x, y, modifiers.ctrlOrCmd, true);
				updateConstructionSelection();
				break;
			case DRAG_DOT:
				if (pasteDragSelectionToDestination()) {
					onLayoutChange();
				}
		}
		if (activeStatisticsDataRange != null && statisticsView != null) {
			statisticsView.commitInput();
		}
		activeStatisticsDataRange = null;
		autoscrollColumn = autoscrollRow = false;
		resetDragAction();
		if (shouldOpenEditor) {
			showCellEditor(pendingEditorActivationCoords, true);
		}
		pendingEditorActivationCoords = null;
	}

	/**
	 * If there are multiple selections present, the current selection should stay as it was if
	 * <ul>
	 * <li>Multiple Rows <b>only</b> are selected</li>
	 * <li>Multiple Columns <b>only</b> are selected</li>
	 * <li>Only single or multiple cells are selected (no whole rows / columns)</li>
	 * <li>All cells are selected</li>
	 * </ul>
	 * @return Whether the selection should be kept for showing the context menu
	 */
	private boolean shouldKeepSelectionForContextMenu() {
		return selectionController.isSingleSelectionType();
	}

	// Mouse drag

	private void setDragStartLocationFromSelection() {
		Selection lastSelection = selectionController.getLastSelection();
		if (lastSelection == null) {
			return;
		}
		TabularRange lastRange = lastSelection.getRange();
		dragState = new DragState(MouseCursor.DEFAULT, lastRange.getMinRow(), lastRange.getMinColumn());
	}

	@NonNull DragState getDragAction(double x, double y) {
		Point draggingDot = getDraggingDotLocation();
		if (draggingDot != null && draggingDot.distanceTo(x, y) < DOT_CATCH_RADIUS) {
			return new DragState(
					MouseCursor.DRAG_DOT,
					layout.findRow(y + viewport.getMinY()),
					layout.findColumn(x + viewport.getMinX()));
		}
		return layout.getResizeAction(x, y, viewport);
	}

	private void resetDragAction() {
		dragState = new DragState(MouseCursor.DEFAULT, -1, -1);
	}

	@Nullable Point getDraggingDotLocation() {
		if (isEditorActive() || activeStatisticsDataRange != null) {
			return null;
		}
		List<TabularRange> visibleSelections = getVisibleSelections();
		if (!visibleSelections.isEmpty()) {
			TabularRange lastSelection = visibleSelections.get(visibleSelections.size() - 1);
			Rectangle bounds = layout.getBounds(lastSelection, viewport);
			if (bounds != null
					&& bounds.getMaxX() > layout.getRowHeaderWidth()
					&& bounds.getMaxY() > layout.getColumnHeaderHeight()) {
				return new Point(bounds.getMaxX(), bounds.getMaxY());
			}
			return null;
		}
		return null;
	}

	/**
	 * @see Spreadsheet#scrollForDragIfNeeded()
	 */
	void scrollForDragIfNeeded() {
		if (viewportAdjuster == null) {
			return;
		}
		if (cellDragPasteHandler != null
				&& cellDragPasteHandler.getDragPasteDestinationRange() != null) {
			double oldViewportX = viewport.getMinX();
			double oldViewportY = viewport.getMinY();
			adjustDataDimensionsForDrag();
			if (viewportAdjuster != null) {
				viewport = viewportAdjuster.scrollForDrag(
						lastPointerPositionX,
						lastPointerPositionY,
						viewport,
						cellDragPasteHandler.destinationShouldExtendVertically(
								findRowOrHeader(lastPointerPositionY)));
			}
			setDestinationForDragPaste(
					lastPointerPositionX + viewport.getMinX() - oldViewportX,
					lastPointerPositionY + viewport.getMinY() - oldViewportY);
		} else if (autoscrollRow || autoscrollColumn) {
			viewport = viewportAdjuster.scrollForDrag(
					lastPointerPositionX, lastPointerPositionY, viewport, autoscrollRow);
			extendSelectionByDrag(
					Math.max(lastPointerPositionX, layout.getRowHeaderWidth()),
					Math.max(lastPointerPositionY, layout.getColumnHeaderHeight()),
					false,
					false);
		}
	}

	private void adjustDataDimensionsForDrag() {
		while (canAddColumn()
				&& lastPointerPositionX + viewport.getMinX()
						> layout.getTotalWidth() - layout.getRowHeaderWidth()) {
			insertColumnRight();
		}
		while (canAddRow()
				&& lastPointerPositionY + viewport.getMinY()
						> layout.getTotalHeight() - layout.getColumnHeaderHeight()) {
			insertRowBottom();
		}
	}

	/**
	 * @return The {@link TabularRange} that indicates the destination for the drag paste
	 */
	@Nullable TabularRange getDragPasteSelection() {
		if (cellDragPasteHandler == null) {
			return null;
		}
		return cellDragPasteHandler.getDragPasteDestinationRange();
	}

	private void setDestinationForDragPaste(double x, double y) {
		if (cellDragPasteHandler == null) {
			return;
		}
		int row = findRowOrHeader(y);
		int column = findColumnOrHeader(x);
		cellDragPasteHandler.setDestinationForPaste(row, column);
	}

	private boolean pasteDragSelectionToDestination() {
		if (cellDragPasteHandler == null) {
			return false;
		}
		Selection lastSelection = getLastSelection();
		TabularRange destinationRange = cellDragPasteHandler.getDragPasteDestinationRange();
		if (lastSelection == null || destinationRange == null) {
			return false;
		}
		boolean success = cellDragPasteHandler.pasteToDestination();
		cellDragPasteHandler.setRangeToCopy(null);
		TabularRange mergedRange = lastSelection.getRange().getRectangularUnion(destinationRange);
		if (mergedRange != null) {
			select(mergedRange, false, true);
		} else {
			select(destinationRange, false, false);
		}
		return success;
	}

	private void extendSelectionByDrag(double x, double y, boolean addSelection, boolean pointerUp) {
		if (dragState.startColumn >= 0 || dragState.startRow >= 0) {
			int row = Math.min(findRowOrHeader(y), tabularData.numberOfRows() - 1);
			int column = Math.min(findColumnOrHeader(x), tabularData.numberOfColumns() - 1);
			if (row == -1 && dragState.startRow != -1) {
				autoscrollRow = true;
				return;
			}
			if (column == -1 && dragState.startColumn != -1) {
				autoscrollColumn = true;
				return;
			}
			TabularRange range = new TabularRange(dragState.startRow, dragState.startColumn, row, column);
			selectionController.select(new Selection(range), false, addSelection);
			if (column >= layout.findColumn(viewport.getMaxX())) {
				autoscrollColumn = true;
			}
			if (row >= layout.findRow(viewport.getMaxY())) {
				autoscrollRow = true;
			}
			if (pointerUp && viewportAdjuster != null) {
				viewport = viewportAdjuster.adjustViewportIfNeeded(row, column, viewport);
			}
		}
		handleCellReferenceInsertion();
		updateStatisticsRangeSelection();
	}

	private void updateConstructionSelection() {
		if (selectionDelegate == null) {
			return;
		}
		Selection firstSelection = selectionController.getSelections().findFirst().orElse(null);
		if (firstSelection != null) {
			List<T> selectedObjects = new ArrayList<>();
			intersectWithDataRange(firstSelection).forEach((row, col) -> {
				T cellContent = tabularData.contentAt(row, col);
				if (cellContent != null) {
					selectedObjects.add(cellContent);
				}
			});
			selectionDelegate.setSelectedObjects(selectedObjects);
		}
	}

	private void handleCellReferenceInsertion() {
		Optional<Selection> first = selectionController.getSelections().findFirst();
		if (isEditorActive()
				&& editor.isComputedCell()
				&& first.isPresent()
				&& first.get().getType() == SelectionType.CELLS
				&& !first.get().getRange().contains(editor.row, editor.column)) {
			editor.updateReference(first.get().getName(tabularData));
			TabularRange editorRect = new TabularRange(editor.row, editor.column);
			selectionController.select(new Selection(editorRect), false, false);
		}
	}

	private void resizeRow(double y) {
		double height = layout.getHeightForRowResize(dragState.startRow, y + viewport.getMinY());
		layout.setHeightForRows(height, dragState.startRow, dragState.startRow);
		resizeCellEditorToMatchCell();
	}

	private void resizeAllSelectedRows(double y) {
		Stream<Selection> selections = getSelections();
		double height = layout.getHeightForRowResize(dragState.startRow, y + viewport.getMinY());
		selections.forEach(selection -> {
			if (selection.getType() == SelectionType.ROWS) {
				layout.setHeightForRows(
						height, selection.getRange().getMinRow(), selection.getRange().getMaxRow());
			}
		});
	}

	private void resizeColumn(double x) {
		double width = layout.getWidthForColumnResize(dragState.startColumn, x + viewport.getMinX());
		layout.setWidthForColumns(width, dragState.startColumn, dragState.startColumn);
		resizeCellEditorToMatchCell();
	}

	private void resizeAllSelectedColumns(double x) {
		Stream<Selection> selections = getSelections();
		double width = layout.getWidthForColumnResize(dragState.startColumn, x + viewport.getMinX());
		selections.forEach(selection -> {
			if (selection.getType() == SelectionType.COLUMNS) {
				layout.setWidthForColumns(
						width, selection.getRange().getMinColumn(), selection.getRange().getMaxColumn());
			}
		});
	}

	// Key events

	/**
	 * Handles keys being pressed
	 * @param keyCode Key Code
	 * @param key Unicode value
	 * @param modifiers Modifiers
	 * @return whether this was handled
	 */
	public boolean handleKeyPressed(int keyCode, @Nullable String key, @NonNull Modifiers modifiers) {
		boolean cellSelectionChanged = false;

		if (selectionController.hasSelection()) {
			switch (keyCode) {
				case JavaKeyCodes.VK_LEFT:
					moveByArrowKey(Direction.Left, modifiers);
					cellSelectionChanged = true;
					break;
				case JavaKeyCodes.VK_TAB:
					moveRight(modifiers.shift);
					cellSelectionChanged = true;
					break;
				case JavaKeyCodes.VK_RIGHT:
					moveByArrowKey(Direction.Right, modifiers);
					cellSelectionChanged = true;
					break;
				case JavaKeyCodes.VK_UP:
					moveByArrowKey(Direction.Up, modifiers);
					cellSelectionChanged = true;
					break;
				case JavaKeyCodes.VK_DOWN:
					moveByArrowKey(Direction.Down, modifiers);
					cellSelectionChanged = true;
					break;
				case JavaKeyCodes.VK_A:
					// Ctrl + Shift + A represents a global shortcut (Toggle Algebra-View)
					if (modifiers.ctrlOrCmd && !modifiers.shift) {
						selectionController.selectAll();
						return true;
					}
					startTyping(key, modifiers);
					break;
				case JavaKeyCodes.VK_CONTEXT_MENU:
					if (controlsDelegate != null) {
						selectionController.getSelections().findFirst().ifPresent(sel -> {
							int fromRow = sel.getRange().getMinRow();
							int toRow = sel.getRange().getMaxRow();
							int fromCol = sel.getRange().getMinColumn();
							int toCol = sel.getRange().getMaxColumn();
							Rectangle bounds = layout.getBounds(toRow, toCol);
							showContextMenu(bounds.getMaxX(), bounds.getMaxY(), fromRow, toRow, fromCol, toCol);
						});
					}
					break;
				case JavaKeyCodes.VK_ENTER:
					showCellEditorAtSelection(true);
					return true;
				case JavaKeyCodes.VK_DELETE:
				case JavaKeyCodes.VK_BACK_SPACE:
				case JavaKeyCodes.VK_CLEAR:
					deleteSelectedCells();
					break;
				case JavaKeyCodes.VK_X:
					if (modifiers.ctrlOrCmd) {
						cutSelections();
						return true;
					}
					startTyping(key, modifiers);
					break;
				case JavaKeyCodes.VK_C:
					if (modifiers.ctrlOrCmd) {
						copySelections();
						return true;
					}
					startTyping(key, modifiers);
					break;
				case JavaKeyCodes.VK_V:
					if (modifiers.ctrlOrCmd) {
						pasteToSelections(selectionController.getSelections().map(Selection::getRange));
						return true;
					}
					startTyping(key, modifiers);
					break;
				default:
					startTyping(key, modifiers);
			}
		}
		if (cellSelectionChanged) {
			updateConstructionSelection();
			adjustViewportIfNeeded();
		}
		// Moves are always consumed, otherwise the global key dispatcher could interfere by
		// changing cell values or moving the GV.
		// Other keys with Ctrl may be global shortcuts.
		return cellSelectionChanged || !modifiers.ctrlOrCmd;
	}

	/**
	 * Saves current editor content, moves to the next cell in given direction.
	 *
	 * @param keyCode arrow key, e.g. {@code JavaKeyCodes.VK_UP}
	 */
	void onArrow(int keyCode) {
		if (keyCode == JavaKeyCodes.VK_UP && editor != null && editor.row == 0) {
			return;
		}
		if (keyCode == JavaKeyCodes.VK_LEFT && editor != null && editor.column == 0) {
			return;
		}
		saveContentAndHideCellEditor();
		handleKeyPressed(keyCode, "", Modifiers.NONE);
	}

	/**
	 * Hides the cell editor if active, moves input focus down by one cell, and adjusts the
	 * viewport if necessary.
	 */
	void onEnter() {
		commitInput();
		moveDown(false);
		adjustViewportIfNeeded();
		showCellEditorAtSelection(true);
	}

	/**
	 * Hides the cell editor if acgive, moves input focus right by one cell, and adjusts the
	 * viewport if necessary.
	 */
	void onTab() {
		commitInput();
		hideCellEditor();
		moveRight(false);
		adjustViewportIfNeeded();
	}

	/**
	 * Hides the cell editor if active.
	 */
	void onEsc() {
		discardInput();
		hideCellEditor();
	}

	void onEditorTextOrCursorPositionChanged() {
		editor.resizeToFitContent();

		SpreadsheetReferences editorReferences =
				new SpreadsheetReferences(getEditorCellReferences(), getCurrentEditorCellReference());
		SpreadsheetReferences previousReferences = this.editorReferences;
		this.editorReferences = editorReferences;
		if (!Objects.equals(previousReferences, editorReferences)) {
			notifyRepaintNeeded();
		}
	}

	private void startTyping(@Nullable String key, @NonNull Modifiers modifiers) {
		if (modifiers.ctrlOrCmd || modifiers.alt || StringUtil.empty(key)) {
			return;
		}
		if (editor == null || !editor.isVisible()) {
			showCellEditorAtSelection(false);
		}
		if (editor != null) {
			editor.type(key);
		}
	}

	/**
	 * @param extendingCurrentSelection True if the current selection should expand, false else
	 */
	void moveUp(boolean extendingCurrentSelection) {
		if (isCellMoveBlocked(Direction.Up)) {
			readNoMoreCells();
		}
		selectionController.moveUp(extendingCurrentSelection);
	}

	/**
	 * @param extendingCurrentSelection True if the current selection should expand, false else
	 */
	void moveDown(boolean extendingCurrentSelection) {
		if (isCellMoveBlocked(Direction.Down)) {
			readNoMoreCells();
		}
		Selection lastSelection = selectionController.getLastSelection();
		if (lastSelection != null
				&& canAddRow()
				&& lastSelection.getRange().getMaxRow() == tabularData.numberOfRows() - 1) {
			insertRowBottom();
		}
		selectionController.moveDown(extendingCurrentSelection, layout.numberOfRows());
	}

	/**
	 * @param extendingCurrentSelection True if the current selection should expand, false else
	 */
	void moveLeft(boolean extendingCurrentSelection) {
		if (isCellMoveBlocked(Direction.Left)) {
			readNoMoreCells();
		}
		selectionController.moveLeft(extendingCurrentSelection);
	}

	/**
	 * @param extendingCurrentSelection True if the current selection should expand, false else
	 */
	void moveRight(boolean extendingCurrentSelection) {
		if (isCellMoveBlocked(Direction.Right)) {
			readNoMoreCells();
		}
		Selection lastSelection = selectionController.getLastSelection();
		if (lastSelection != null
				&& canAddColumn()
				&& lastSelection.getRange().getMaxColumn() == tabularData.numberOfColumns() - 1) {
			insertColumnRight();
		}
		selectionController.moveRight(extendingCurrentSelection, layout.numberOfColumns());
	}

	/**
	 * Moves the selection by one cell, or with Ctrl to the next data boundary
	 * (see {@link #findDataBoundary}). Shift extends the selection instead.
	 * Selections of whole rows/columns always move by one cell.
	 */
	private void moveByArrowKey(Direction direction, @NonNull Modifiers modifiers) {
		Selection lastSelection = selectionController.getLastSelection();
		if (!modifiers.ctrlOrCmd
				|| lastSelection == null
				|| lastSelection.getType() != SelectionType.CELLS) {
			switch (direction) {
				case Up -> moveUp(modifiers.shift);
				case Down -> moveDown(modifiers.shift);
				case Left -> moveLeft(modifiers.shift);
				case Right -> moveRight(modifiers.shift);
			}
			return;
		}
		TabularRange range = lastSelection.getRange();
		// when extending, continue from the corner opposite to the anchor
		int row = modifiers.shift ? range.getToRow() : range.getFromRow();
		int column = modifiers.shift ? range.getToColumn() : range.getFromColumn();
		SpreadsheetCoords target = findDataBoundary(row, column, direction);
		if (target.row == row && target.column == column) {
			readNoMoreCells();
		}
		selectionController.selectCell(target.row, target.column, modifiers.shift, false);
	}

	/**
	 * Finds the target of Ctrl+Arrow - The last cell of the current block of non-empty cells,
	 * otherwise the first cell of the next block if there is any,
	 * otherwise the first/last cell of the row/column.
	 * @param row Start row
	 * @param column Start column
	 * @param direction Direction of the move
	 * @return The target cell, or the start cell if it is already at the edge.
	 */
	private @NonNull SpreadsheetCoords findDataBoundary(int row, int column, Direction direction) {
		int rowStep =
				switch (direction) {
					case Up -> -1;
					case Down -> 1;
					default -> 0;
				};
		int columnStep =
				switch (direction) {
					case Left -> -1;
					case Right -> 1;
					default -> 0;
				};
		int targetRow = row + rowStep;
		int targetColumn = column + columnStep;
		if (!isInTable(targetRow, targetColumn)) {
			return new SpreadsheetCoords(row, column);
		}
		if (!isEmptyCell(row, column) && !isEmptyCell(targetRow, targetColumn)) {
			// move to its last cell when inside a block
			while (isInTable(targetRow + rowStep, targetColumn + columnStep)
					&& !isEmptyCell(targetRow + rowStep, targetColumn + columnStep)) {
				targetRow += rowStep;
				targetColumn += columnStep;
			}
		} else { // move to the first cell of the next block, or to the edge if there is none
			while (isEmptyCell(targetRow, targetColumn)
					&& isInTable(targetRow + rowStep, targetColumn + columnStep)) {
				targetRow += rowStep;
				targetColumn += columnStep;
			}
		}
		return new SpreadsheetCoords(targetRow, targetColumn);
	}

	private boolean isInTable(int row, int column) {
		return row >= 0
				&& column >= 0
				&& row < tabularData.numberOfRows()
				&& column < tabularData.numberOfColumns();
	}

	private boolean isEmptyCell(int row, int column) {
		return tabularData.contentAt(row, column) == null;
	}

	private boolean isCellMoveBlocked(Direction direction) {
		Selection lastSelection = selectionController.getLastSelection();
		if (lastSelection == null) {
			return false;
		}
		TabularRange range = lastSelection.getRange();
		return switch (direction) {
			case Up -> range.getMinRow() == 0;
			case Down -> !canAddRow() && range.getMaxRow() == tabularData.numberOfRows() - 1;
			case Left -> range.getMinColumn() == 0;
			case Right -> !canAddColumn() && range.getMaxColumn() == tabularData.numberOfColumns() - 1;
		};
	}

	/**
	 * @return whether a row can be inserted
	 */
	boolean canAddRow() {
		return tabularData.numberOfRows() < Spreadsheet.MAX_ROWS;
	}

	/**
	 * @return whether a column can be inserted
	 */
	boolean canAddColumn() {
		return tabularData.numberOfColumns() < Spreadsheet.MAX_COLUMNS;
	}

	private @Nullable SpreadsheetCoords cellCoords(double x, double y) {
		int row = findRowOrHeader(y);
		int column = findColumnOrHeader(x);
		if (row < 0 || column < 0) {
			return null;
		}
		return new SpreadsheetCoords(row, column);
	}

	// Context menu

	private void showContextMenu(double x, double y, int fromRow, int toRow, int fromCol, int toCol) {
		if (controlsDelegate != null) {
			controlsDelegate.showContextMenu(
					contextMenuBuilder.build(fromRow, toRow, fromCol, toCol), new Point(x, y));
		}
		resetDragAction();
	}

	/**
	 * @return Spreadsheet context menu items for the current selection. This is used on mobile
	 * platforms only.
	 */
	public List<ContextMenuItem> getMobileContextMenuItemsForSelection() {
		return contextMenuBuilder.build(
				selectionController.getUppermostSelectedRowIndex(),
				selectionController.getBottommostSelectedRowIndex(),
				selectionController.getLeftmostSelectedColumnIndex(),
				selectionController.getRightmostSelectedColumnIndex(),
				true);
	}

	/**
	 * @param identifier category identifier
	 * @return all items for given category
	 */
	public List<ContextMenuItem> getMenuItems(ContextMenuItem.Identifier identifier) {
		switch (identifier) {
			case CALCULATE:
				return contextMenuBuilder.getCalculateItems();
			case STATISTICS:
				return contextMenuBuilder.getStatisticsItems();
			case CREATE_CHART:
				return contextMenuBuilder.getChartItems();
			case CREATE:
				return contextMenuBuilder.getCreateItems();
			default:
				return Collections.emptyList();
		}
	}

	// Copy / Paste

	private void initCopyPasteCut() {
		if (copyPasteCut == null && controlsDelegate != null) {
			copyPasteCut = new CopyPasteCutTabularDataImpl<>(
					tabularData, controlsDelegate.getClipboard(), layout, selectionController);
		}
	}

	void setCopyPasteCut(@Nullable CopyPasteCutTabularData copyPasteCut) {
		this.copyPasteCut = copyPasteCut;
	}

	void pasteCells(int row, int column) {
		if (copyPasteCut == null) {
			return;
		}
		if (!selectionController.hasSelection()) {
			pasteToSelections(Stream.of(new TabularRange(row, column)));
		} else {
			pasteToSelections(selectionController.getSelections().map(Selection::getRange));
		}
	}

	void copyCells(int row, int column) {
		if (copyPasteCut == null) {
			return;
		}
		if (!selectionController.hasSelection()) {
			copyPasteCut.copyDeep(new TabularRange(row, row, column, column));
		} else {
			selectionController
					.getSelections()
					.forEach(selection -> copyPasteCut.copyDeep(selection.getRange()));
		}
	}

	void cutCells(int row, int column) {
		if (copyPasteCut == null) {
			return;
		}
		if (!selectionController.hasSelection()) {
			copyPasteCut.cut(new TabularRange(row, row, column, column));
			updateLayout(column, row);
		} else {
			selectionController
					.getSelections()
					.forEach(selection -> copyPasteCut.cut(selection.getRange()));
			updateLayout(
					selectionController.getLeftmostSelectedColumnIndex(),
					selectionController.getUppermostSelectedRowIndex());
		}
	}

	private void cutSelections() {
		if (copyPasteCut == null) {
			return;
		}
		getSelections().forEach(selection -> copyPasteCut.cut(selection.getRange()));
		updateLayout(
				selectionController.getLeftmostSelectedColumnIndex(),
				selectionController.getUppermostSelectedRowIndex());
	}

	private void copySelections() {
		if (copyPasteCut == null) {
			return;
		}
		getSelections().forEach(selection -> copyPasteCut.copyDeep(selection.getRange()));
	}

	private void pasteToSelections(@NonNull Stream<TabularRange> destinations) {
		if (copyPasteCut == null) {
			return;
		}
		List<TabularRange> destinationSnapshot = destinations.toList();
		copyPasteCut.readExternalClipboard(externalContent -> {
			int oldColumns = getLayout().numberOfColumns();
			int oldRows = getLayout().numberOfRows();
			String[][] data = externalContent == null
					? null
					: DataImport.parseExternalData(null, externalContent, true);
			destinationSnapshot.forEach(destination -> copyPasteCut.paste(destination, data));
			if (copyPasteCut != null) {
				copyPasteCut.selectPastedContent();
			}
			updateLayout(oldColumns - 1, oldRows - 1);
		});
	}

	// Calculations

	void calculate1VarStatistics(Statistic statistic) {
		Selection last = getLastSelection();
		TabularRange range = last == null ? null : last.getRange();
		if (range == null) {
			return;
		}
		if (range.isSingleCell()) {
			processCalculate(statistic, -1, -1, -1, -1, range.getMinRow(), range.getMinColumn(), true);
		} else if (range.isEntireColumn()) {
			processCalculate(
					statistic,
					0,
					range.getMinColumn(),
					getLayout().numberOfRows() - 2,
					range.getMaxColumn(),
					getLayout().numberOfRows() - 1,
					range.getMaxColumn(),
					false);
		} else if (range.isEntireRow()) {
			processCalculate(
					statistic,
					range.getMinRow(),
					0,
					range.getMaxRow(),
					getLayout().numberOfColumns() - 2,
					range.getMaxRow(),
					getLayout().numberOfColumns() - 1,
					false);
		} else if (range.isPartialColumn()) {
			processCalculate(
					statistic,
					range.getMinRow(),
					range.getMinColumn(),
					range.getMaxRow(),
					range.getMaxColumn(),
					range.getMaxRow() + 1,
					range.getMaxColumn(),
					false);
		} else if (range.isPartialRow()) {
			processCalculate(
					statistic,
					range.getMinRow(),
					range.getMinColumn(),
					range.getMaxRow(),
					range.getMaxColumn(),
					range.getMaxRow(),
					range.getMaxColumn() + 1,
					false);
		} else {
			// multiple part of columns and rows
			processCalculate(
					statistic,
					range.getMinRow(),
					range.getMinColumn(),
					range.getMaxRow(),
					range.getMaxColumn(),
					range.getMaxRow() + 1,
					range.getMaxColumn(),
					false);
		}
	}

	private void processCalculate(
			Statistic statistic,
			int fromRow,
			int fromCol,
			int toRow,
			int toCol,
			int destRow,
			int destCol,
			boolean showEditor) {
		String curCommand = getCalculateString(statistic, fromRow, fromCol, toRow, toCol);
		tabularData.getCellProcessor().process(curCommand, destRow, destCol);
		updateSelectionAndScroll(destRow, destCol);
		if (showEditor) {
			showCellEditor(destRow, destCol, true);
			editor
					.cellEditor
					.getMathField()
					.onKeyPressed(new KeyEvent(JavaKeyCodes.VK_LEFT, KeyEvent.KeyboardType.INTERNAL));
		}
	}

	private void updateSelectionAndScroll(int destinationRow, int destinationCol) {
		Selection selection = new Selection(destinationRow, destinationCol);
		selectionController.select(selection, false, false);
		if (viewport != null && viewportAdjuster != null) {
			viewport = viewportAdjuster.adjustViewportIfNeeded(destinationRow, destinationCol, viewport);
		}
	}

	private String getCalculateString(
			Statistic statistic, int fromRow, int fromCol, int toRow, int toCol) {
		StringBuilder sb = new StringBuilder();
		sb.append("=");
		sb.append(statistic.getCommandName());
		sb.append("(");
		if (fromRow > -1 && fromCol > -1 && toRow > -1 && toCol > -1) {
			sb.append(tabularData.getCellName(fromRow, fromCol))
					.append(":")
					.append(tabularData.getCellName(toRow, toCol));
		}
		sb.append(")");

		return sb.toString();
	}

	// Statistics

	/**
	 * Hides the previous statistics view and shows the one variable statistics.
	 * If something unexpected happens (missing delegate or selection), it won't open the new view.
	 */
	public void showOneVarStatistics() {
		showStatisticsView(statisticsViewDelegate == null ? null : calculateOneVarStatistics());
	}

	/**
	 * Hides the previous statistics view and shows the two variable statistics.
	 * If something unexpected happens (missing delegate or selection), it won't open the new view.
	 */
	public void showTwoVarStatistics() {
		showStatisticsView(statisticsViewDelegate == null ? null : calculateTwoVarStatistics());
	}

	/**
	 * Hides the previous statistics view and shows the frequency table.
	 * If something unexpected happens (missing delegate or selection), it won't open the new view.
	 */
	public void showFrequencyTable() {
		showStatisticsView(statisticsViewDelegate == null ? null : calculateFrequencyTable());
	}

	/**
	 * Hides the previous statistics view and shows the regression.
	 * If something unexpected happens (missing delegate or selection), it won't open the new view.
	 */
	public void showRegression() {
		showStatisticsView(statisticsViewDelegate == null ? null : calculateRegression());
	}

	void closeStatisticsView() {
		showStatisticsView(null);
	}

	private void showStatisticsView(@Nullable SpreadsheetStatisticsView<?> newStatisticsView) {
		activeStatisticsDataRange = null;
		if (statisticsView != null) {
			statisticsView.tearDown();
			statisticsView = null;
			statisticsReferences = null;
			notifyRepaintNeeded();
		}
		statisticsView = newStatisticsView;
		if (statisticsViewDelegate != null) {
			statisticsViewDelegate.statisticsViewChanged();
		}
	}

	SpreadsheetStatisticsView.@Nullable OneVar calculateOneVarStatistics() {
		TabularRange range = getStatisticsSelectionRange();
		if (range == null || spreadsheetStatistics == null) {
			return null;
		}
		return spreadsheetStatistics.getOneVarStatistics(range, this::statisticsReferencesChanged);
	}

	SpreadsheetStatisticsView.@Nullable TwoVar calculateTwoVarStatistics() {
		TabularRange range = getStatisticsSelectionRange();
		if (range == null || spreadsheetStatistics == null) {
			return null;
		}
		return spreadsheetStatistics.getTwoVarStatistics(range, this::statisticsReferencesChanged);
	}

	SpreadsheetStatisticsView.@Nullable Regression calculateRegression() {
		TabularRange range = getStatisticsSelectionRange();
		if (range == null || spreadsheetStatistics == null) {
			return null;
		}
		return spreadsheetStatistics.getRegression(range, this::statisticsReferencesChanged);
	}

	SpreadsheetStatisticsView.@Nullable FrequencyTable calculateFrequencyTable() {
		TabularRange range = getStatisticsSelectionRange();
		if (range == null || spreadsheetStatistics == null) {
			return null;
		}
		return spreadsheetStatistics.getFrequencyTable(range, this::statisticsReferencesChanged);
	}

	private void statisticsReferencesChanged(
			@Nullable SpreadsheetReference focusedReference,
			@Nullable List<SpreadsheetReference> unfocusedReferences) {
		statisticsReferences = unfocusedReferences == null
				? null
				: new SpreadsheetReferences(unfocusedReferences, focusedReference);
		notifyRepaintNeeded();
	}

	private TabularRange getStatisticsSelectionRange() {
		Selection last = getLastSelection();
		TabularRange range = last == null ? null : last.getRange();
		return range == null || spreadsheetStatistics == null
				? null
				: range.restrictInfiniteRangeTo(tabularData.numberOfRows(), getLayout().numberOfColumns());
	}

	private void updateStatisticsRangeSelection() {
		if (activeStatisticsDataRange == null || statisticsView == null) {
			return;
		}
		Selection selection = getLastSelection();
		if (selection == null || selection.getType() != SelectionType.CELLS) {
			return;
		}
		SpreadsheetReference selectedReference = new SpreadsheetReference(selection.getRange());
		statisticsView.updateInputRange(selectedReference, activeStatisticsDataRange);
	}

	void createObject(ContextMenuItem.Identifier type) {
		if (constructionDelegate != null
				&& constructionDelegate.createObject(type, getSelectionRanges())) {
			storeUndoInfo();
		}
	}

	// Charts

	void createChart(ContextMenuItem.Identifier chartType) {
		switch (chartType) {
			case PIE_CHART:
				Selection last = getLastSelection();
				if (last != null) {
					TabularRange range = last.getRange();
					createPieChart(range);
				}
				break;
			case BAR_CHART:
			case HISTOGRAM:
				createChartWithTwoParameters(getSelectionRanges(), chartType);
				break;
			case LINE_CHART:
				createLineChart(getSelectionRanges());
				break;
			case BOX_PLOT:
				createBoxPlot(getSelectionRanges());
				break;
			default:
				break;
		}
	}

	private List<TabularRange> getSelectionRanges() {
		return selectionController
				.getSelections()
				.map(Selection::getRange)
				.collect(Collectors.toList());
	}

	private void createPieChart(TabularRange range) {
		if (constructionDelegate == null || controlsDelegate == null) {
			return;
		}
		if (range.isEntireColumn()
				|| range.isPartialColumn() && !range.isPartialRow() && !range.isEntireRow()) {
			constructionDelegate.createPieChart(tabularData, range);
		} else {
			controlsDelegate.showSnackbar(
					range.isSingleCell() ? "StatsDialog.NoData" : "ChartError.OneColumn");
		}
	}

	private void createChartWithTwoParameters(
			List<TabularRange> ranges, ContextMenuItem.Identifier chartType) {
		if (constructionDelegate == null || controlsDelegate == null) {
			return;
		}
		ChartError chartError = ChartError.validateForTwoColumns(ranges);
		if (chartError == ChartError.NONE) {
			switch (chartType) {
				case BAR_CHART:
					constructionDelegate.createBarChart(tabularData, ranges);
					break;
				case HISTOGRAM:
					constructionDelegate.createHistogram(tabularData, ranges);
					break;
				default:
			}
		} else {
			controlsDelegate.showSnackbar(chartError.getErrorKey());
		}
	}

	private void createLineChart(List<TabularRange> ranges) {
		if (constructionDelegate == null || controlsDelegate == null) {
			return;
		}
		ChartError chartError = ChartError.validateForMoreColumns(ranges);
		if (chartError == ChartError.NONE) {
			if (ranges.size() == 1) {
				constructionDelegate.createLineGraph(tabularData, ranges.get(0));
			} else {
				constructionDelegate.createLineGraph(tabularData, ranges);
			}
		} else {
			controlsDelegate.showSnackbar(chartError.getErrorKey());
		}
	}

	private void createBoxPlot(List<TabularRange> ranges) {
		if (constructionDelegate == null || controlsDelegate == null) {
			return;
		}
		ChartError chartError = ChartError.validateRangesForBoxPlot(ranges);
		if (chartError != ChartError.NONE) {
			controlsDelegate.showSnackbar(chartError.getErrorKey());
			return;
		}
		constructionDelegate.createBoxPlot(tabularData, ranges);
	}

	// Autocomplete

	void onEditorTextChanged() {
		updateTextMode();
		updateAutoCompleteSearchPrefix();
	}

	boolean handleKeyPress(int keyCode) {
		if (controlsDelegate == null) {
			return false;
		}

		switch (keyCode) {
			case JavaKeyCodes.VK_LEFT:
			case JavaKeyCodes.VK_RIGHT:
			case JavaKeyCodes.VK_UP:
			case JavaKeyCodes.VK_DOWN:
			case JavaKeyCodes.VK_ENTER:
				return controlsDelegate.handleKeyPressForAutoComplete(keyCode);
			case JavaKeyCodes.VK_ESCAPE:
				if (controlsDelegate.isAutoCompleteSuggestionsVisible()) {
					controlsDelegate.hideAutoCompleteSuggestions();
					return true;
				}
				break;
			default:
				break;
		}
		return false;
	}

	private void updateAutoCompleteSearchPrefix() {
		Rectangle editorBounds = getEditorBounds();
		if (editor == null || editorBounds == null || controlsDelegate == null) {
			return;
		}
		MathFieldInternal mathField = editor.cellEditor.getMathField();
		if (mathField.getEditorState().isInsideQuotes()
				|| mathField.getInputController().getPlainTextMode()) {
			return;
		}
		String searchPrefix = editor.cellEditor.getMathField().getCharactersLeftOfCursor();
		if (tabularData.getCellProcessor().isTooShortForAutocomplete(searchPrefix)
				|| !editor.cellEditor.getMathField().getText().startsWith("=")) {
			controlsDelegate.hideAutoCompleteSuggestions();
			return;
		}
		controlsDelegate.showAutoCompleteSuggestions(searchPrefix, editorBounds);
	}

	/**
	 * Decides if input should be handled as plain text (e.g. SPACE is replace it with dot if
	 * not plain text mode).
	 */
	private void updateTextMode() {
		if (editor == null) {
			return;
		}
		MathFieldInternal mathField = editor.cellEditor.getMathField();
		String text = mathField.getText();
		boolean isPlainTextMode = editor.cellEditor.isLinearInput() || !text.startsWith("=");
		boolean oldPlainTextMode = mathField.getInputController().getPlainTextMode();
		if (oldPlainTextMode != isPlainTextMode) {
			mathField.getInputController().setPlainTextMode(isPlainTextMode);
			mathField.parse(text);
		}
	}

	// Editor

	private final class Editor {
		private final @NonNull SpreadsheetCellEditor cellEditor;
		private @Nullable SpreadsheetMathFieldAdapter mathFieldAdapter;

		@Nullable Rectangle bounds;

		int row;
		int column;

		@Nullable T previousCellContent;

		Editor(@NonNull SpreadsheetCellEditor cellEditor) {
			this.cellEditor = cellEditor;
		}

		private void showAt(int row, int column, boolean editExistingContent) {
			this.row = row;
			this.column = column;
			MathFieldInternal mathField = cellEditor.getMathField();
			previousCellContent = tabularData.contentAt(row, column);
			String content = editExistingContent
					? cellEditor.getCellDataSerializer().getStringForEditor(previousCellContent)
					: "";
			if (cellEditor.isLinearInput()) {
				mathField.setPlainText(content);
			} else {
				mathField.parse(content);
			}

			// If the cell editor is reused without first hiding it,
			// remove the old listener and add the new one after reinitializing.
			mathField.removeMathFieldListener(mathFieldAdapter);
			if (mathFieldAdapter != null) {
				mathField.unregisterMathFieldInternalListener(mathFieldAdapter);
			}

			mathFieldAdapter = new SpreadsheetMathFieldAdapter(
					mathField, row, column, cellEditor.getCellProcessor(), SpreadsheetController.this);
			mathField.addMathFieldListener(mathFieldAdapter);
			mathField.registerMathFieldInternalListener(mathFieldAdapter);

			mathField.setUnhandledKeyListener(mathFieldAdapter);

			bounds = layout.getBounds(new TabularRange(row, column), viewport);
			if (bounds != null) {
				cellEditor.show(bounds.insetBy(1, 1), viewport, getAlignment(row, column));
			}
		}

		/**
		 * Update the editor's position and size to match the table cell bounds. If the editor
		 * is active, grow the editor to fit the content.
		 */
		private void updateBoundsToMatchCell() {
			bounds = layout.getBounds(new TabularRange(row, column), viewport);
			// note: this is also called on rotation / spreadsheet size change, so the editor's
			// preferred content width needs to be used if the editor is active
			resizeToFitContent();
		}

		/**
		 * Update the editor's size (without changing the position) to fit the content.
		 */
		private void resizeToFitContent() {
			if (bounds == null) {
				return;
			}
			bounds = editorBoundsFittingContent();
			cellEditor.updatePosition(bounds.insetBy(1, 1), viewport);
			notifyRepaintNeeded();
		}

		/**
		 * The editor's current bounds, with the width adjusted to match the editor's fitting
		 * content width.
		 * Note: must only be called when the editor is active and bounds is not null.
		 */
		private @NonNull Rectangle editorBoundsFittingContent() {
			assert bounds != null : "Bounds should not be null";
			double availableWidth = Math.max(0, viewport.getWidth() - bounds.origin.x - 1);
			double clampedFittingWidth = Math.min(availableWidth, cellEditor.getFittingContentWidth());
			double finalWidth = Math.max(bounds.getWidth(), clampedFittingWidth);
			return new Rectangle(bounds.origin, new Size(finalWidth, bounds.getHeight()));
		}

		private void hide() {
			cellEditor.getMathField().removeMathFieldListener(mathFieldAdapter);
			bounds = null;
			cellEditor.hide();
		}

		private boolean isVisible() {
			return bounds != null;
		}

		private void type(@Nullable String key) {
			if (key == null) {
				return;
			}
			KeyboardInputAdapter.type(cellEditor.getMathField(), key);
		}

		private void commitInput() {
			if (mathFieldAdapter != null) {
				mathFieldAdapter.commitInput();
			}
			previousCellContent = null;
		}

		private void discardInput() {
			// restore previous cell content
			tabularData.setContent(row, column, previousCellContent);
			previousCellContent = null;
		}

		private boolean isComputedCell() {
			return cellEditor.getMathField().getText().startsWith("=");
		}

		/**
		 * @param expressionReader ExpressionReader
		 * @return The serialized, textual content of the cell editor.
		 * If the {@code expressionReader} is undefined, simply returns the plain text content.
		 */
		private @NonNull String getEditorContent(@Nullable ExpressionReader expressionReader) {
			if (expressionReader != null) {
				return ScreenReaderSerializer.fullDescription(
						cellEditor.getMathField().getFormula().getRootNode(), expressionReader.getAdapter());
			}
			return cellEditor.getMathField().getText();
		}

		private void updateReference(String reference) {
			Predicate<CharacterNode> predicate = w -> w.isCharacter() || ":".equals(w.getUnicodeString());
			MathFieldInternal mfi = cellEditor.getMathField();
			String currentWord = mfi.getCharactersLeftOfCursorMatching(predicate);
			KeyboardInputAdapter.ensureTrailingCommaAsOperator(mfi.getEditorState(), currentWord);
			boolean spaceNeeded = !currentWord.isEmpty();

			String activeReference = getCurrentCellRangeCandidate();
			if (activeReference != null
					&& SpreadsheetReferenceParsing.parseReference(activeReference) != null) {
				moveCursorToEndOfReference();
				mfi.deleteCurrentCharSequence(REFERENCE_CHARACTER);
				spaceNeeded = false;
			}

			type(spaceNeeded ? " " + reference : reference);
		}

		private void moveCursorToEndOfReference() {
			EditorState state = cellEditor.getMathField().getEditorState();
			SequenceNode sequence = state.getCurrentNode();
			while (state.getCurrentOffset() < sequence.size()
					&& sequence.getChild(state.getCurrentOffset()) instanceof CharacterNode
					&& REFERENCE_CHARACTER.test(
							(CharacterNode) sequence.getChild(state.getCurrentOffset()))) {
				state.incCurrentOffset();
			}
		}

		private @Nullable String getCurrentCellRangeCandidate() {
			String candidate =
					cellEditor.getMathField().getCharactersAroundCursorMatching(REFERENCE_CHARACTER);
			return candidate == null || candidate.isEmpty() ? null : candidate;
		}
	}
}
