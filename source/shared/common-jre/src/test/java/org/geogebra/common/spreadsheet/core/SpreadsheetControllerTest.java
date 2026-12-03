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

import static org.geogebra.common.spreadsheet.core.ContextMenuItem.Identifier;
import static org.geogebra.common.spreadsheet.core.ContextMenuItem.Identifier.DELETE_COLUMN;
import static org.geogebra.common.spreadsheet.core.ContextMenuItem.Identifier.DELETE_ROW;
import static org.geogebra.common.spreadsheet.core.ContextMenuItem.Identifier.INSERT_COLUMN_LEFT;
import static org.geogebra.common.spreadsheet.core.ContextMenuItem.Identifier.INSERT_COLUMN_RIGHT;
import static org.geogebra.common.spreadsheet.core.ContextMenuItem.Identifier.INSERT_ROW_ABOVE;
import static org.geogebra.common.spreadsheet.core.ContextMenuItem.Identifier.INSERT_ROW_BELOW;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.junit.jupiter.api.Assertions.fail;

import java.util.ArrayList;
import java.util.List;
import java.util.stream.Collectors;

import org.geogebra.common.AppCommonFactory;
import org.geogebra.common.awt.AwtFactory;
import org.geogebra.common.awt.GColor;
import org.geogebra.common.factories.AwtFactoryCommon;
import org.geogebra.common.factories.FormatFactory;
import org.geogebra.common.io.FactoryProviderCommon;
import org.geogebra.common.jre.factory.FormatFactoryJre;
import org.geogebra.common.jre.headless.AppCommon;
import org.geogebra.common.jre.util.UtilFactoryJre;
import org.geogebra.common.kernel.statistics.Statistic;
import org.geogebra.common.main.ScreenReader;
import org.geogebra.common.spreadsheet.TestTabularData;
import org.geogebra.common.spreadsheet.kernel.ChartBuilder;
import org.geogebra.common.spreadsheet.style.SpreadsheetStyling;
import org.geogebra.common.util.SyntaxAdapterImpl;
import org.geogebra.common.util.shape.Point;
import org.geogebra.common.util.shape.Rectangle;
import org.geogebra.common.util.shape.Size;
import org.geogebra.editor.share.controller.EditorState;
import org.geogebra.editor.share.editor.MathFieldInternal;
import org.geogebra.editor.share.event.KeyEvent;
import org.geogebra.editor.share.input.KeyboardInputAdapter;
import org.geogebra.editor.share.tree.FunctionNode;
import org.geogebra.editor.share.tree.PlaceholderNode;
import org.geogebra.editor.share.tree.SequenceNode;
import org.geogebra.editor.share.util.JavaKeyCodes;
import org.geogebra.test.LocalizationCommonUTF;
import org.geogebra.test.annotation.Issue;
import org.jspecify.annotations.NonNull;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.ValueSource;

import com.himamis.retex.renderer.share.platform.FactoryProvider;

class SpreadsheetControllerTest
		implements SpreadsheetControlsDelegate<String>, SpreadsheetConstructionDelegate {

	private static final Modifiers CTRL = new Modifiers(false, true, false, false);
	private static final Modifiers CTRL_SHIFT = new Modifiers(false, true, true, false);

	private AppCommon app;
	private SpreadsheetController<String> controller;
	private TabularData<String> tabularData;
	private TestSpreadsheetCellEditor cellEditor;
	private SpreadsheetStyling spreadsheetStyling;
	private TableLayout layout;
	private ClipboardInterface clipboard;
	private ViewportAdjusterDelegate viewportAdjusterDelegate;
	private Rectangle viewport;
	private boolean autoCompleteShown = false;
	private String autoCompleteSearchPrefix = "";
	private final List<Integer> receivedKeys = new ArrayList<>();
	private final List<String> accessibilityAnnouncements = new ArrayList<>();
	private String chartCommand = "";
	private String chartError = "";

	@BeforeAll
	static void setupOnce() {
		UtilFactoryJre.setupRegexFactory();
		// required by MathField
		FactoryProvider.setInstance(new FactoryProviderCommon());
		AwtFactory.setPrototypeIfNull(new AwtFactoryCommon());
		// required by StringTemplate static initializer
		FormatFactory.setPrototypeIfNull(new FormatFactoryJre());
	}

	@BeforeEach
	void setup() {
		app = AppCommonFactory.create();
		spreadsheetStyling = new SpreadsheetStyling();
		clipboard = new TestClipboard();

		tabularData = new TestTabularData();
		cellEditor = new TestSpreadsheetCellEditor(tabularData);
		cellEditor
				.getMathField()
				.getInputController()
				.setSyntaxAdapter(new SyntaxAdapterImpl(app.getKernel()));
		controller = new SpreadsheetController<>(tabularData, spreadsheetStyling);
		controller.setControlsDelegate(this);
		controller.setSpreadsheetConstructionDelegate(this);

		layout = controller.getLayout();
		setViewport(new Rectangle(
				0,
				layout.getRowHeaderWidth() + layout.defaultColumnWidth * 2.5,
				0,
				layout.getColumnHeaderHeight() + layout.defaultRowHeight * 2.5));
		viewportAdjusterDelegate = new ViewportAdjusterDelegate() {
			@Override
			public void setScrollPosition(double x, double y) {
				viewport = viewport.translatedBy(x, y);
			}

			@Override
			public double getScrollBarWidth() {
				return 5;
			}

			@Override
			public void updateScrollableContentSize(Size size) {
				// not needed
			}
		};
		controller.setViewportAdjustmentHandler(viewportAdjusterDelegate);
	}

	@Test
	void testViewportIsAdjustedRightwardsWithArrowKey() {
		controller.selectCell(1, 1, false, false);
		fakeRightArrowPress();
		assertNotEquals(0, viewport.getMinX(), 0);
	}

	@Test
	void testViewportIsAdjustedRightwardsWithMouseClick() {
		setViewport(new Rectangle(
				0,
				layout.getRowHeaderWidth() + layout.defaultColumnWidth + 10,
				0,
				layout.getColumnHeaderHeight() + layout.defaultRowHeight + 10));
		controller.handlePointerDown(
				layout.getRowHeaderWidth() + layout.defaultColumnWidth + 10,
				layout.getColumnHeaderHeight() + 10,
				Modifiers.NONE);
		assertNotEquals(0, viewport.getMinX(), 0);
	}

	@Test
	void testViewportIsNotAdjustedRightwardsWithArrowKey() {
		setViewport(new Rectangle(
				0,
				layout.getRowHeaderWidth() + layout.defaultColumnWidth * 3 + 10,
				0,
				layout.getColumnHeaderHeight() + layout.defaultRowHeight + 10));
		controller.selectCell(2, 0, false, false);
		fakeRightArrowPress();
		assertEquals(0, viewport.getMinX(), 0);
	}

	@Test
	void testViewportIsNotAdjustedRightwardsWithMouseClick() {
		setViewport(new Rectangle(
				0,
				layout.getRowHeaderWidth() + layout.defaultColumnWidth + 10,
				0,
				layout.getColumnHeaderHeight() + layout.defaultRowHeight + 10));
		controller.handlePointerDown(
				layout.getRowHeaderWidth() + 10, layout.getColumnHeaderHeight() + 5, Modifiers.NONE);
		assertEquals(0, viewport.getMinX(), 0);
	}

	@Test
	void testViewportShouldNotBeAdjustedWhenMovingLeftAtLeftmostPositionWithArrowKey() {
		controller.selectCell(0, 0, false, false);
		fakeLeftArrowPress();
		assertEquals(0, viewport.getMinX(), 0);
	}

	@Test
	void testViewportIsNotAdjustedHorizontallyWithArrowKey() {
		setViewport(new Rectangle(
				0,
				layout.getRowHeaderWidth() + 2 * layout.defaultColumnWidth + 10,
				0,
				layout.getColumnHeaderHeight() + layout.defaultRowHeight + 10));
		controller.selectCell(2, 0, false, false);
		fakeRightArrowPress();
		assertEquals(0, viewport.getMinX(), 0);
		fakeLeftArrowPress();
		assertEquals(0, viewport.getMinX(), 0);
	}

	@Test
	void testViewportIsAdjustedDownwardsWithArrowKey() {
		setViewport(new Rectangle(
				0,
				layout.getRowHeaderWidth() + layout.defaultColumnWidth + 10,
				0,
				layout.getColumnHeaderHeight() + layout.defaultRowHeight + 10));
		controller.selectCell(1, 1, false, false);
		fakeDownArrowPress();
		assertNotEquals(0, viewport.getMinY(), 0);
	}

	@Test
	void testViewportIsAdjustedDownwardsWithMouseClick() {
		controller.handlePointerDown(
				layout.getRowHeaderWidth() + 10, layout.getColumnHeaderHeight() + 80, Modifiers.NONE);
		assertNotEquals(0, viewport.getMinY(), 0);
	}

	@Test
	void testViewportIsNotAdjustedDownwardsWithArrowKey() {
		controller.selectCell(0, 0, false, false);
		fakeDownArrowPress();
		assertEquals(0, viewport.getMinY(), 0);
	}

	@Test
	void testViewportIsNotAdjustedDownwardsWithMouseClick() {
		controller.handlePointerDown(
				layout.getRowHeaderWidth() + 10, layout.getColumnHeaderHeight() + 30, Modifiers.NONE);
		assertEquals(0, viewport.getMinY(), 0);
	}

	@Test
	void testViewportShouldNotBeAdjustedWhenMovingUpAtTopmostPositionWithArrowKey() {
		controller.selectCell(0, 2, false, false);
		fakeUpArrowPress();
		assertEquals(0, viewport.getMinY(), 0);
	}

	@Test
	void testViewportIsNotAdjustedUpwardsWithArrowKey() {
		setViewport(new Rectangle(
				0,
				layout.getRowHeaderWidth() + layout.defaultColumnWidth * 2 + 10,
				0,
				layout.getColumnHeaderHeight() + layout.defaultRowHeight * 3 + 10));
		controller.selectCell(2, 1, false, false);
		fakeDownArrowPress();
		double verticalScrollPosition = viewport.getMinY();
		fakeUpArrowPress();
		assertEquals(verticalScrollPosition, viewport.getMinY(), 0);
	}

	@Test
	void testViewportIsAdjustedForRightmostColumnWithArrowKey() {
		controller.selectCell(0, 99, false, false);
		fakeRightArrowPress();
		assertNotEquals(0, viewport.getMinX(), 0);
	}

	@Test
	void testViewportIsAdjustedForLowermostRowWithArrowKey() {
		controller.selectCell(99, 0, false, false);
		fakeDownArrowPress();
		assertNotEquals(0, viewport.getMinY(), 0);
	}

	@Test
	void testMoveDownAtMaxRowsDoesNotGrowSpreadsheet() {
		SpreadsheetController<?> cappedController =
				createControllerWithDimensions(new TestTabularData(Spreadsheet.MAX_ROWS, 5));

		cappedController.selectCell(Spreadsheet.MAX_ROWS - 1, 0, false, false);
		cappedController.moveDown(false);

		assertEquals(Spreadsheet.MAX_ROWS, cappedController.getLayout().numberOfRows());
		assertEquals(
				Spreadsheet.MAX_ROWS - 1, cappedController.getLastSelection().getRange().getMinRow());
	}

	@Test
	void testMoveRightAtMaxColumnsDoesNotGrowSpreadsheet() {
		SpreadsheetController<?> cappedController =
				createControllerWithDimensions(new TestTabularData(5, Spreadsheet.MAX_COLUMNS));

		cappedController.selectCell(0, Spreadsheet.MAX_COLUMNS - 1, false, false);
		cappedController.moveRight(false);

		assertEquals(Spreadsheet.MAX_COLUMNS, cappedController.getLayout().numberOfColumns());
		assertEquals(
				Spreadsheet.MAX_COLUMNS - 1,
				cappedController.getLastSelection().getRange().getMinColumn());
	}

	@Test
	void testTappingOnResizeRowWhileEverythingIsSelected() {
		// Tap of top left corner (select everything)
		double x = layout.getRowHeaderWidth() / 2;
		double y = layout.getRowHeaderWidth() / 2;
		controller.handlePointerDown(x, y, Modifiers.NONE);
		controller.handlePointerUp(x, y, Modifiers.NONE);

		try {
			// Tap on the edge of row 1 and 2 in the row header
			y = layout.getColumnHeaderHeight() + layout.defaultRowHeight;
			controller.handlePointerDown(x, y, Modifiers.NONE);
			controller.handlePointerUp(x, y, Modifiers.NONE);
		} catch (Exception exception) {
			fail("Tapping on the edge of row 1 and 2 in the row header caused exception: " + exception);
		}
	}

	@Test
	void testTappingOnResizeRowWhileRowIsSelected() {
		// Select row 1 and 2
		controller.selectRow(1, false, false);
		controller.selectRow(2, true, false);

		double initialSpreadsheetHeight = controller.getLayout().getTotalHeight();

		// Tap on the edge of row 1 and 2 in the row header
		double x = layout.getRowHeaderWidth() / 2;
		double y = layout.getColumnHeaderHeight() + layout.defaultRowHeight;
		controller.handlePointerDown(x, y, Modifiers.NONE);
		controller.handlePointerUp(x, y, Modifiers.NONE);

		assertEquals(initialSpreadsheetHeight, controller.getLayout().getTotalHeight(), 0.0);
	}

	private SpreadsheetController<String> createControllerWithDimensions(
			TestTabularData tabularData) {
		SpreadsheetController<String> cappedController =
				new SpreadsheetController<>(tabularData, new SpreadsheetStyling());
		cappedController.setControlsDelegate(this);
		cappedController.setSpreadsheetConstructionDelegate(this);
		return cappedController;
	}

	@Test
	void testMovingLeftSelectsOnlySingleCell() {
		controller.select(new TabularRange(1, 2, 1, 1), false, false);
		fakeLeftArrowPress();
		assertTrue(controller.getLastSelection().contains(1, 1));
	}

	@Test
	void testMovingDownSelectsOnlySingleCell() {
		controller.select(new TabularRange(2, 2, 3, 3), false, false);
		fakeDownArrowPress();
		assertTrue(controller.getLastSelection().contains(3, 2));
	}

	@Test
	void testMovingRightAndDownSelectsMultipleCells() {
		controller.select(new TabularRange(1, 1, 3, 3), false, false);
		controller.handleKeyPressed(
				JavaKeyCodes.VK_RIGHT, "", new Modifiers(false, false, true, false));
		controller.handleKeyPressed(JavaKeyCodes.VK_DOWN, "", new Modifiers(false, false, true, false));
		assertEquals(4, controller.getLastSelection().getRange().getToColumn());
		assertEquals(4, controller.getLastSelection().getRange().getToRow());
	}

	@ParameterizedTest
	@Issue("APPS-8125")
	@CsvSource({
		"37, 5, 0", // Left
		"38, 0, 5", // Up
		"39, 5, 99", // Right
		"40, 99, 5" // Down
	})
	void testCtrlArrowOnEmptySheetMovesToEdge(int keyCode, int row, int column) {
		controller.selectCell(5, 5, false, false);
		controller.handleKeyPressed(keyCode, "", CTRL);
		assertEquals(new TabularRange(row, column), controller.getLastSelection().getRange());
		// moving to the edge must not grow the table
		assertEquals(100, layout.numberOfRows());
		assertEquals(100, layout.numberOfColumns());
	}

	@ParameterizedTest
	@Issue("APPS-8125")
	@CsvSource({
		"37, 5, 0, 5, 5", // Left
		"38, 0, 5, 5, 5", // Up
		"39, 5, 5, 5, 99", // Right
		"40, 5, 5, 99, 5" // Down
	})
	void testCtrlShiftArrowOnEmptySheetExtendsToEdge(
			int keyCode, int minRow, int minColumn, int maxRow, int maxColumn) {
		controller.selectCell(5, 5, false, false);
		controller.handleKeyPressed(keyCode, "", CTRL_SHIFT);
		TabularRange range = controller.getLastSelection().getRange();
		assertEquals(minRow, range.getMinRow());
		assertEquals(minColumn, range.getMinColumn());
		assertEquals(maxRow, range.getMaxRow());
		assertEquals(maxColumn, range.getMaxColumn());
	}

	@Test
	@Issue("APPS-8125")
	void testCtrlShiftArrowKeepsSelectionAnchor() {
		controller.select(new TabularRange(2, 2, 4, 4), false, false);
		controller.handleKeyPressed(JavaKeyCodes.VK_UP, "", CTRL_SHIFT);
		TabularRange range = controller.getLastSelection().getRange();
		assertEquals(0, range.getMinRow());
		assertEquals(2, range.getMaxRow());
		assertEquals(2, range.getMinColumn());
		assertEquals(4, range.getMaxColumn());
	}

	@Test
	@Issue("APPS-8125")
	void testCtrlDownAtLastRowDoesNotAddRow() {
		addCellDescriptionBuilderAndAccessibilityDelegate(controller, tabularData);
		controller.selectCell(99, 0, false, false);
		accessibilityAnnouncements.clear();
		controller.handleKeyPressed(JavaKeyCodes.VK_DOWN, "", CTRL);
		assertEquals(100, layout.numberOfRows());
		assertEquals(new TabularRange(99, 0), controller.getLastSelection().getRange());
		assertTrue(accessibilityAnnouncements.contains("No more cells."));
	}

	@ParameterizedTest
	@Issue("APPS-8125")
	@ValueSource(
			ints = {JavaKeyCodes.VK_LEFT, JavaKeyCodes.VK_UP, JavaKeyCodes.VK_RIGHT, JavaKeyCodes.VK_DOWN
			})
	void testArrowKeysWithCtrlAreConsumed(int keyCode) {
		controller.selectCell(5, 5, false, false);
		assertTrue(controller.handleKeyPressed(keyCode, "", CTRL));
		assertTrue(controller.handleKeyPressed(keyCode, "", CTRL_SHIFT));
	}

	@Test
	@Issue("APPS-8125")
	void testUnhandledCtrlShortcutIsNotConsumed() {
		controller.selectCell(5, 5, false, false);
		assertFalse(controller.handleKeyPressed(JavaKeyCodes.VK_S, "s", CTRL));
	}

	@Test
	@Issue("APPS-8125")
	void testCtrlDownMovesBetweenDataBoundaries() {
		fillCells(new TabularRange(2, 0, 4, 0));
		fillCells(new TabularRange(6, 0, 8, 0));
		controller.selectCell(0, 0, false, false);
		for (int expectedRow : List.of(2, 4, 6, 8, 99, 99)) {
			controller.handleKeyPressed(JavaKeyCodes.VK_DOWN, "", CTRL);
			assertEquals(
					new TabularRange(expectedRow, 0), controller.getLastSelection().getRange());
		}
	}

	@Test
	@Issue("APPS-8125")
	void testCtrlUpMovesBetweenDataBoundaries() {
		fillCells(new TabularRange(2, 0, 4, 0));
		fillCells(new TabularRange(6, 0, 8, 0));
		controller.selectCell(99, 0, false, false);
		for (int expectedRow : List.of(8, 6, 4, 2, 0, 0)) {
			controller.handleKeyPressed(JavaKeyCodes.VK_UP, "", CTRL);
			assertEquals(
					new TabularRange(expectedRow, 0), controller.getLastSelection().getRange());
		}
	}

	@Test
	@Issue("APPS-8125")
	void testCtrlRightAndLeftMoveBetweenDataBoundaries() {
		fillCells(new TabularRange(0, 2, 0, 4));
		controller.selectCell(0, 0, false, false);
		for (int expectedColumn : List.of(2, 4, 99)) {
			controller.handleKeyPressed(JavaKeyCodes.VK_RIGHT, "", CTRL);
			assertEquals(
					new TabularRange(0, expectedColumn), controller.getLastSelection().getRange());
		}
		for (int expectedColumn : List.of(4, 2, 0)) {
			controller.handleKeyPressed(JavaKeyCodes.VK_LEFT, "", CTRL);
			assertEquals(
					new TabularRange(0, expectedColumn), controller.getLastSelection().getRange());
		}
	}

	@Test
	@Issue("APPS-8125")
	void testCtrlArrowFromEmptyCellBetweenBlocks() {
		fillCells(new TabularRange(2, 0, 4, 0));
		fillCells(new TabularRange(6, 0, 8, 0));
		controller.selectCell(5, 0, false, false);
		controller.handleKeyPressed(JavaKeyCodes.VK_DOWN, "", CTRL);
		assertEquals(new TabularRange(6, 0), controller.getLastSelection().getRange());
		controller.selectCell(5, 0, false, false);
		controller.handleKeyPressed(JavaKeyCodes.VK_UP, "", CTRL);
		assertEquals(new TabularRange(4, 0), controller.getLastSelection().getRange());
	}

	@Test
	@Issue("APPS-8125")
	void testCtrlShiftDownExtendsSelectionToDataBoundaries() {
		fillCells(new TabularRange(2, 0, 4, 0));
		fillCells(new TabularRange(6, 0, 8, 0));
		controller.selectCell(2, 0, false, false);
		for (int expectedMaxRow : List.of(4, 6, 8, 99)) {
			controller.handleKeyPressed(JavaKeyCodes.VK_DOWN, "", CTRL_SHIFT);
			TabularRange range = controller.getLastSelection().getRange();
			assertEquals(2, range.getMinRow());
			assertEquals(expectedMaxRow, range.getMaxRow());
		}
	}

	@Test
	@Issue("APPS-8125")
	void testCtrlShiftArrowOnlyScansColumnOfMovingCorner() {
		fillCells(new TabularRange(3, 1, 3, 1));
		fillCells(new TabularRange(5, 2, 7, 2));
		controller.select(new TabularRange(1, 1, 2, 2), false, false);
		controller.handleKeyPressed(JavaKeyCodes.VK_DOWN, "", CTRL_SHIFT);
		TabularRange range = controller.getLastSelection().getRange();
		assertEquals(1, range.getMinRow());
		assertEquals(5, range.getMaxRow());
		assertEquals(1, range.getMinColumn());
		assertEquals(2, range.getMaxColumn());
	}

	@Test
	@Issue("APPS-8125")
	void testCtrlArrowOnRowOrColumnSelectionMovesByOneCell() {
		controller.selectColumn(2, false, false);
		controller.handleKeyPressed(JavaKeyCodes.VK_DOWN, "", CTRL);
		assertEquals(new TabularRange(1, 2), controller.getLastSelection().getRange());

		controller.selectRow(3, false, false);
		controller.handleKeyPressed(JavaKeyCodes.VK_RIGHT, "", CTRL_SHIFT);
		assertEquals(new TabularRange(3, -1, 3, -1), controller.getLastSelection().getRange());
	}

	@Test
	void testInsertingColumnAppliesCorrectWidth() {
		runContextItemAt(1, 1, DELETE_COLUMN);
		controller.getLayout().setWidthForColumns(150, 1, 1);
		runContextItemAt(1, 1, ContextMenuItem.Identifier.INSERT_COLUMN_RIGHT);
		assertEquals(
				150,
				controller.getLayout().getWidth(2),
				0,
				"The inserted column should apply the width of the previously selected one!");
	}

	@Test
	void testInsertingRowAppliesCorrectHeight() {
		runContextItemAt(1, 1, DELETE_ROW);
		controller.getLayout().setHeightForRows(80, 2, 2);
		runContextItemAt(2, 2, INSERT_ROW_BELOW);
		assertEquals(
				80,
				controller.getLayout().getHeight(3),
				0,
				"The inserted row should apply the width of the previously selected one!");
	}

	@Test
	void testDeletingColumnResizesColumnWidth() {
		controller.getLayout().setWidthForColumns(150, 2, 2);
		controller.getLayout().setWidthForColumns(200, 3, 3);
		runContextItemAt(2, 2, DELETE_COLUMN);
		assertEquals(
				200,
				controller.getLayout().getWidth(2),
				0,
				"After deleting the 3rd column, it should change its width!");
	}

	@Test
	void testInsertingColumnRightwardShouldChangeSelection() {
		runContextItemAt(2, 2, DELETE_COLUMN);
		selectCells(0, 1, 0, 1);
		runContextItemAt(0, 1, INSERT_COLUMN_RIGHT);
		assertTrue(
				controller.getLastSelection().contains(0, 2),
				"The current selection should move when a column is inserted!");
		assertTrue(
				controller.isOnlyCellSelected(0, 2), "There should be no more than 1 cell selected!");
	}

	@Test
	void testInsertingColumnLeftwardShouldNotChangeSelection() {
		runContextItemAt(1, 1, DELETE_COLUMN);
		selectCells(1, 2, 1, 2);
		runContextItemAt(1, 2, INSERT_COLUMN_LEFT);
		assertTrue(
				controller.getLastSelection().contains(1, 2),
				"The current selection should stay when a column is inserted to the left!");
		assertTrue(
				controller.isOnlyCellSelected(1, 2), "There should be no more than 1 cell selected!");
	}

	@Test
	void testInsertingRowBelowShouldChangeSelection() {
		runContextItemAt(2, 2, DELETE_ROW);
		selectCells(1, 1, 1, 1);
		runContextItemAt(1, 1, INSERT_ROW_BELOW);
		assertTrue(
				controller.getLastSelection().contains(2, 1),
				"The current selection should move when a row is inserted below!");
		assertTrue(
				controller.isOnlyCellSelected(2, 1), "There should be no more than 1 cell selected!");
	}

	@Test
	void testInsertingRowAboveShouldNotChangeSelection() {
		runContextItemAt(2, 2, DELETE_ROW);
		selectCells(2, 2, 2, 2);
		runContextItemAt(2, 2, INSERT_ROW_ABOVE);
		assertTrue(
				controller.getLastSelection().contains(2, 2),
				"The current selection should stay when a row is inserted above!");
		assertTrue(
				controller.isOnlyCellSelected(2, 2), "There should be no more than 1 cell selected!");
	}

	@Test
	void testDeletingRowResizesRowHeight() {
		controller.getLayout().setHeightForRows(80, 1, 1);
		controller.getLayout().setHeightForRows(120, 2, 2);
		runContextItemAt(1, 1, DELETE_ROW);
		assertEquals(
				120,
				controller.getLayout().getHeight(1),
				0,
				"After deleting the 2nd row, it should change its height!");
	}

	@Test
	void testRightClickingMultiCellSelectionShouldNotChangeSelection() {
		selectCells(0, 0, 1, 1);
		controller.handlePointerDown(
				layout.getRowHeaderWidth() + 10,
				layout.getColumnHeaderHeight() + 10,
				new Modifiers(false, false, false, true));
		assertEquals(1, controller.getSelections().count());
		assertEquals(
				new TabularRange(0, 0, 1, 1),
				controller.getSelections().findFirst().get().getRange());
	}

	@Test
	void deleteColumnsForRectangularSelection() {
		selectCells(-1, 1, -1, 60);
		runContextItemAt(1, 1, DELETE_COLUMN);
		// the first column is not selected, 60 columns were deleted, the remaining 39 are selected
		assertEquals(
				List.of(new TabularRange(-1, 1, -1, 39)),
				controller.getSelections().map(Selection::getRange).collect(Collectors.toList()));
	}

	@Test
	void deleteRowsForRectangularSelection() {
		selectCells(1, -1, 60, -1);
		runContextItemAt(1, 1, DELETE_ROW);
		// the first row is not selected, 60 rows were deleted, the remaining 39 are selected
		assertEquals(
				List.of(new TabularRange(1, -1, 39, -1)),
				controller.getSelections().map(Selection::getRange).collect(Collectors.toList()));
	}

	private void runContextItemAt(int row, int column, Identifier id) {
		ContextMenuItem contextMenuItem = new ContextMenuBuilder(controller)
				.build(row, column).stream()
						.filter(item -> item.getIdentifier().equals(id))
						.findAny()
						.orElse(null);
		if (contextMenuItem == null) {
			fail("No such menu item at (" + row + ", " + column + "): " + id);
		}
		if (!(contextMenuItem instanceof ContextMenuItem.ActionableItem)) {
			fail("Item at (" + row + ", " + column + "): " + id + " is not runnable");
		}
		((ContextMenuItem.ActionableItem) contextMenuItem).performAction();
	}

	@Test
	void testRightClickingMultiRowAndColumnSelectionShouldChangeSelection() {
		controller.selectRow(0, false, false);
		controller.selectColumn(2, false, true);
		controller.handlePointerDown(
				layout.getRowHeaderWidth() + 10,
				layout.getColumnHeaderHeight() + 10,
				new Modifiers(false, false, false, true));
		assertEquals(1, controller.getSelections().count());
		assertEquals(
				new TabularRange(0, 0, 0, 0),
				controller.getSelections().findFirst().get().getRange());
	}

	// Cell editing

	@Test
	void testPointerDownOnSelectedCellDoesNotActivateEditor() {
		controller.selectCell(0, 0, false, false);
		Point cellCenter = getCenter(0, 0);
		controller.handlePointerDown(cellCenter.x, cellCenter.y, Modifiers.NONE);
		assertFalse(controller.isEditorActive());
	}

	@Test
	void testActivateCellEditorByClickOnSelectedCell() {
		controller.selectCell(0, 0, false, false);
		simulateCellMouseClick(0, 0, 1);
		assertTrue(controller.isEditorActive());
	}

	@Test
	void testDraggingFromSelectedCellExtendsSelectionWithoutActivatingEditor() {
		controller.selectCell(0, 0, false, false);
		Point cellCenter = getCenter(0, 0);

		controller.handlePointerDown(cellCenter.x, cellCenter.y, Modifiers.NONE);
		cellCenter = getCenter(0, 1);
		controller.handlePointerMove(cellCenter.x, cellCenter.y, Modifiers.NONE);
		controller.handlePointerUp(cellCenter.x, cellCenter.y, Modifiers.NONE);

		assertFalse(controller.isEditorActive());
		assertEquals(new TabularRange(0, 0, 0, 1), controller.getLastSelection().getRange());
	}

	@Test
	void testActivateCellEditorByDoubleClickingCell() {
		simulateCellMouseClick(0, 0, 2);
		assertTrue(controller.isEditorActive());
	}

	@Test
	void testActivateCellEditorByTypingInSelectedCell() {
		controller.selectCell(0, 0, false, false);
		controller.handleKeyPressed(JavaKeyCodes.VK_EQUALS, "=", Modifiers.NONE);
		assertTrue(controller.isEditorActive());
	}

	@Test
	void testReturnCommitsCellEditorChangesAndMovesSelection() {
		tabularData.setContent(0, 0, "1");
		simulateCellMouseClick(0, 0, 2);
		assertTrue(controller.isEditorActive());
		simulateKeyPressInCellEditor(JavaKeyCodes.VK_0);
		simulateKeyPressInCellEditor(JavaKeyCodes.VK_ENTER);
		assertEquals("10", tabularData.contentAt(0, 0));
		assertTrue(controller.isEditorActive());
		assertTrue(controller.isOnlyCellSelected(1, 0));
	}

	@Test
	void testTabCommitsCellEditorChanges() {
		tabularData.setContent(0, 0, "1");
		simulateCellMouseClick(0, 0, 2);
		assertTrue(controller.isEditorActive());
		simulateKeyPressInCellEditor(JavaKeyCodes.VK_0);
		simulateKeyPressInCellEditor(JavaKeyCodes.VK_TAB);
		assertFalse(controller.isEditorActive());
		assertEquals("10", tabularData.contentAt(0, 0));
	}

	@Test
	void testEscapeDoesntCommitCellEditorChanges() {
		tabularData.setContent(0, 0, "1");
		simulateCellMouseClick(0, 0, 2);
		assertTrue(controller.isEditorActive());
		simulateKeyPressInCellEditor(JavaKeyCodes.VK_0);
		simulateKeyPressInCellEditor(JavaKeyCodes.VK_ESCAPE);
		assertFalse(controller.isEditorActive());
		assertEquals("1", tabularData.contentAt(0, 0));
	}

	@Test
	void testTypingOverwritesExistingContent() {
		tabularData.setContent(0, 0, "123");
		simulateCellMouseClick(0, 0, 1);
		controller.handleKeyPressed(JavaKeyCodes.VK_EQUALS, "=", Modifiers.NONE);
		assertTrue(controller.isEditorActive());
		simulateKeyPressInCellEditor(JavaKeyCodes.VK_ENTER); // commit input
		assertEquals("=", tabularData.contentAt(0, 0));
	}

	@Test
	void testEscapeAfterTypingRestoresOriginalContent() {
		tabularData.setContent(0, 0, "123");
		simulateCellMouseClick(0, 0, 1);
		controller.handleKeyPressed(JavaKeyCodes.VK_EQUALS, "=", Modifiers.NONE);
		assertTrue(controller.isEditorActive());
		simulateKeyPressInCellEditor(JavaKeyCodes.VK_ESCAPE); // discard input
		assertEquals("123", tabularData.contentAt(0, 0));
	}

	@Test
	void testSpaceShouldNotBeReplacedWithDotForPlainTextMode() {
		simulateCellMouseClick(0, 0, 2);
		simulateKeyPressInCellEditor(JavaKeyCodes.VK_A);
		assertTrue(cellEditor.getMathField().getInputController().getPlainTextMode());

		cellEditor.getCellProcessor().process("A", 0, 0);
		cellEditor
				.getMathField()
				.getInputController()
				.handleChar(cellEditor.getMathField().getEditorState(), ' ');
		assertEquals("A ", cellEditor.getMathField().getText());
	}

	@Test
	@Issue("APPS-7600")
	void textModeShouldUpdateForStats() {
		simulateCellMouseClick(0, 0, 2);
		simulateKeyPressInCellEditor(JavaKeyCodes.VK_1);
		assertTrue(cellEditor.getMathField().getInputController().getPlainTextMode());
		simulateCellMouseClick(0, 1, 1);
		controller.calculate1VarStatistics(Statistic.SUM);
		assertFalse(cellEditor.getMathField().getInputController().getPlainTextMode());
	}

	@Test
	void testSpaceShouldBeReplacedWithDotForEquationMode() {
		simulateCellMouseClick(0, 0, 2);
		simulateKeyPressInCellEditor(JavaKeyCodes.VK_EQUALS);
		simulateKeyPressInCellEditor(JavaKeyCodes.VK_A);
		assertFalse(cellEditor.getMathField().getInputController().getPlainTextMode());

		cellEditor.getCellProcessor().process("=A", 0, 0);
		cellEditor
				.getMathField()
				.getInputController()
				.handleChar(cellEditor.getMathField().getEditorState(), ' ');
		assertEquals("=A*", cellEditor.getMathField().getText());
	}

	@Test
	@Issue("APPS-8198")
	void testTypingReplacesSyntaxPlaceholderInPlainTextMode() {
		simulateCellMouseClick(0, 0, 2);
		MathFieldInternal mathField = cellEditor.getMathField();
		KeyboardInputAdapter.onKeyboardInput(mathField, "abs( x )");
		assertTrue(mathField.getInputController().getPlainTextMode());
		simulateKeyPressInCellEditor(JavaKeyCodes.VK_1);
		FunctionNode abs = assertInstanceOf(
				FunctionNode.class, mathField.getFormula().getRootNode().getChild(0));
		SequenceNode argument = abs.getChild(1);
		assertEquals(1, argument.size());
		assertEquals("abs(1)", mathField.getText());
	}

	@Test
	void testArrowMovesEditor() {
		tabularData.setContent(0, 0, "123");
		simulateCellMouseClick(0, 0, 2);
		assertTrue(controller.isEditorActive());
		cellEditor.getMathField().parse("456");
		simulateKeyPressInCellEditor(JavaKeyCodes.VK_DOWN);
		assertFalse(cellEditor.isShowing());
		controller.handleKeyPressed(JavaKeyCodes.VK_7, "7", Modifiers.NONE); // re-enter edit mode
		assertTrue(cellEditor.isShowing());
		controller.saveContentAndHideCellEditor();
		assertEquals("456", tabularData.contentAt(0, 0));
		assertEquals("7", tabularData.contentAt(1, 0));
	}

	@Test
	void testArrowInFractionDoesNotMoveEditor() {
		tabularData.setContent(0, 0, "123");
		simulateCellMouseClick(0, 0, 2);
		assertTrue(controller.isEditorActive());
		cellEditor.getMathField().parse("2/3");
		// move into numerator
		simulateKeyPressInCellEditor(JavaKeyCodes.VK_LEFT);
		simulateKeyPressInCellEditor(JavaKeyCodes.VK_UP);
		// move into denominator
		simulateKeyPressInCellEditor(JavaKeyCodes.VK_DOWN);
		assertTrue(cellEditor.isShowing());
		controller.saveContentAndHideCellEditor();
		assertEquals("((2)/(3))", tabularData.contentAt(0, 0));
		assertNull(tabularData.contentAt(1, 0));
	}

	@Test
	void arrowsShouldExtendDataSize() {
		controller.selectCell(99, 99, false, false);
		fakeRightArrowPress();
		fakeRightArrowPress();
		fakeDownArrowPress();
		assertEquals(101, tabularData.numberOfRows());
		assertEquals(102, tabularData.numberOfColumns());
	}

	@Test
	void deleteShouldRemoveCells() {
		tabularData.setContent(1, 3, "1");
		selectCells(1, 3, 1, 3);
		controller.handleKeyPressed(JavaKeyCodes.VK_DELETE, "", Modifiers.NONE);
		assertNull(tabularData.contentAt(1, 3));
	}

	@ParameterizedTest
	@CsvSource({"0,2", "2,0"})
	void testCalculatePartOfColumn(int from, int to) {
		tabularData.setContent(0, 0, "1");
		tabularData.setContent(1, 0, "2");
		tabularData.setContent(2, 0, "3");
		selectCells(from, 0, to, 0);
		controller.calculate1VarStatistics(Statistic.MEAN);

		assertEquals("=mean(A1:A3)", tabularData.contentAt(3, 0));
	}

	@ParameterizedTest
	@CsvSource({"0,2", "2,0"})
	void testCalculateMoreColumns(int from, int to) {
		tabularData.setContent(0, 0, "1");
		tabularData.setContent(1, 0, "2");
		tabularData.setContent(2, 0, "3");
		tabularData.setContent(1, 1, "4");
		tabularData.setContent(2, 2, "5");
		selectCells(from, from, to, to);
		controller.calculate1VarStatistics(Statistic.SUM);

		assertNull(tabularData.contentAt(3, 0));
		assertNull(tabularData.contentAt(3, 1));
		assertEquals("=Sum(A1:C3)", tabularData.contentAt(3, 2));
	}

	@Test
	void testCalculateWholeColumn() {
		tabularData.setContent(0, 0, "1");
		tabularData.setContent(1, 0, "2");
		tabularData.setContent(2, 0, "3");
		selectCells(0, 0, tabularData.numberOfRows() - 2, 0);
		controller.calculate1VarStatistics(Statistic.SUM);

		assertEquals("=Sum(A1:A99)", tabularData.contentAt(tabularData.numberOfRows() - 1, 0));
	}

	@ParameterizedTest
	@CsvSource({"0,2", "2,0"})
	void testCalculatePartOfRow(int from, int to) {
		tabularData.setContent(0, 0, "1");
		tabularData.setContent(0, 1, "2");
		tabularData.setContent(0, 2, "3");
		selectCells(0, from, 0, to);
		controller.calculate1VarStatistics(Statistic.MEAN);

		assertEquals("=mean(A1:C1)", tabularData.contentAt(0, 3));
	}

	@Test
	void testThreeCharactersShowAutoCompleteSuggestions() {
		tabularData.setContent(0, 0, "=SU");
		simulateCellMouseClick(0, 0, 2);
		simulateKeyPressInCellEditor(JavaKeyCodes.VK_M);

		assertTrue(autoCompleteShown);
		assertEquals("SUM", autoCompleteSearchPrefix);
	}

	@Test
	void testDeleteFromThreeCharactersShouldHideAutoCompleteSuggestions() {
		tabularData.setContent(0, 0, "=SU");
		simulateCellMouseClick(0, 0, 2);
		simulateKeyPressInCellEditor(JavaKeyCodes.VK_M);
		assertTrue(autoCompleteShown);
		assertEquals("SUM", autoCompleteSearchPrefix);

		simulateKeyPressInCellEditor(JavaKeyCodes.VK_BACK_SPACE);
		assertFalse(autoCompleteShown);
	}

	@Test
	void testShowAutoCompleteSuggestionOnlyOnThirdLetter() {
		simulateCellMouseClick(0, 0, 2);
		simulateKeyPressInCellEditor(JavaKeyCodes.VK_EQUALS);
		simulateKeyPressInCellEditor(JavaKeyCodes.VK_S);
		assertFalse(autoCompleteShown);

		simulateKeyPressInCellEditor(JavaKeyCodes.VK_U);
		assertFalse(autoCompleteShown);

		simulateKeyPressInCellEditor(JavaKeyCodes.VK_M);
		assertTrue(autoCompleteShown);
		assertEquals("SUM", autoCompleteSearchPrefix);
	}

	@Test
	void testAutoCompleteArrowShouldNotMoveCursorOrChangeSelectedCell() {
		tabularData.setContent(0, 0, "=CO");
		simulateCellMouseClick(0, 0, 2);
		simulateKeyPressInCellEditor(JavaKeyCodes.VK_E);
		int cursorPosBeforeArrows = getCellEditor().getMathField().getEditorState().getCurrentOffset();
		int selectedRow = getSelectedRow();
		int selectedColumn = getSelectedColumn();

		simulateKeyPressInCellEditor(JavaKeyCodes.VK_LEFT);
		simulateKeyPressInCellEditor(JavaKeyCodes.VK_DOWN);
		int cursorPosAfterArrows = getCellEditor().getMathField().getEditorState().getCurrentOffset();

		assertEquals(cursorPosBeforeArrows, cursorPosAfterArrows);
		assertEquals(selectedRow, getSelectedRow());
		assertEquals(selectedColumn, getSelectedColumn());
		assertEquals(List.of(JavaKeyCodes.VK_LEFT, JavaKeyCodes.VK_DOWN), receivedKeys);
	}

	@Test
	void testDismissAutoCompleteSuggestionsOnCellSelectionChange() {
		simulateCellMouseClick(0, 0, 2);
		simulateKeyPressInCellEditor(JavaKeyCodes.VK_EQUALS);
		simulateKeyPressInCellEditor(JavaKeyCodes.VK_S);
		simulateKeyPressInCellEditor(JavaKeyCodes.VK_U);
		simulateKeyPressInCellEditor(JavaKeyCodes.VK_M);
		assertTrue(autoCompleteShown);

		simulateCellMouseClick(0, 1, 1);
		assertFalse(autoCompleteShown);
	}

	@Test
	void testDismissAutoCompleteSuggestionsOnEscape() {
		simulateCellMouseClick(0, 0, 2);
		simulateKeyPressInCellEditor(JavaKeyCodes.VK_EQUALS);
		simulateKeyPressInCellEditor(JavaKeyCodes.VK_S);
		simulateKeyPressInCellEditor(JavaKeyCodes.VK_U);
		simulateKeyPressInCellEditor(JavaKeyCodes.VK_M);
		assertTrue(autoCompleteShown);

		simulateKeyPressInCellEditor(JavaKeyCodes.VK_ESCAPE);
		assertFalse(autoCompleteShown);
	}

	@Test
	@Issue("APPS-7764")
	void testNoAutoCompleteSuggestionsInsideQuotes() {
		simulateCellMouseClick(0, 0, 2);
		simulateKeyPressInCellEditor(JavaKeyCodes.VK_EQUALS);
		simulateKeyPressInCellEditor(JavaKeyCodes.VK_S);
		simulateKeyPressInCellEditor(JavaKeyCodes.VK_U);
		simulateKeyPressInCellEditor(JavaKeyCodes.VK_M);
		autoCompleteShown = false; // true at this point, reset
		simulateKeyPressInCellEditor(JavaKeyCodes.VK_OPEN_BRACKET);
		simulateKeyPressInCellEditor('"');
		simulateKeyPressInCellEditor(JavaKeyCodes.VK_S);
		simulateKeyPressInCellEditor(JavaKeyCodes.VK_I);
		simulateKeyPressInCellEditor(JavaKeyCodes.VK_N);
		assertFalse(autoCompleteShown);
		simulateKeyPressInCellEditor(JavaKeyCodes.VK_OPEN_BRACKET);
		assertFalse(autoCompleteShown);
	}

	@Test
	void testInsertingCellReferenceByClick() {
		tabularData.setContent(0, 0, "=2");
		simulateCellMouseClick(1, 0, 2);
		simulateKeyPressInCellEditor(JavaKeyCodes.VK_EQUALS);
		simulateCellMouseClick(0, 0, 1);
		assertEquals("=A1", cellEditor.getMathField().getText());
	}

	@Test
	void testInsertingCellReferenceByClickWithText() {
		tabularData.setContent(0, 0, "=2");
		simulateCellMouseClick(1, 0, 2);
		simulateKeyPressInCellEditor(JavaKeyCodes.VK_EQUALS);
		simulateKeyPressInCellEditor(JavaKeyCodes.VK_P);
		simulateKeyPressInCellEditor(JavaKeyCodes.VK_I);
		simulateCellMouseClick(0, 0, 1);
		assertEquals("=PI*A1", cellEditor.getMathField().getText());
	}

	@Test
	@Issue("APPS-8098")
	void testClickingCellReplacesActiveReference() {
		setViewport(new Rectangle(0, 500, 0, 500));
		tabularData.setContent(0, 0, "=2");
		tabularData.setContent(1, 1, "=3");
		simulateCellMouseClick(3, 0, 2);
		simulateKeyPressInCellEditor(JavaKeyCodes.VK_EQUALS);
		simulateCellMouseClick(0, 0, 1);
		simulateCellMouseClick(1, 1, 1);
		assertEquals("=B2", cellEditor.getMathField().getText());
	}

	@Test
	@Issue("APPS-8098")
	void testClickingCellReplacesActiveRangeReference() {
		setViewport(new Rectangle(0, 500, 0, 500));
		tabularData.setContent(0, 0, "=2");
		tabularData.setContent(1, 0, "=3");
		tabularData.setContent(0, 1, "=4");
		simulateCellMouseClick(3, 0, 2);
		simulateKeyPressInCellEditor(JavaKeyCodes.VK_EQUALS);
		cellEditor.getMathField().insertString("Sum(");
		Point center = getCenter(0, 0);
		controller.handlePointerDown(center.x, center.y, Modifiers.NONE);
		center = getCenter(1, 0);
		controller.handlePointerUp(center.x, center.y, Modifiers.NONE);
		simulateCellMouseClick(0, 1, 1);
		assertEquals("=Sum(B1)", cellEditor.getMathField().getText());
	}

	@Test
	@Issue("APPS-8098")
	void testClickingCellReplacesReferenceAroundCursor() {
		setViewport(new Rectangle(0, 500, 0, 500));
		tabularData.setContent(0, 0, "1");
		tabularData.setContent(1, 0, "2");
		simulateCellMouseClick(2, 0, 2);
		simulateKeyPressInCellEditor(JavaKeyCodes.VK_EQUALS);
		simulateCellMouseClick(0, 0, 1);
		simulateKeyPressInCellEditor(JavaKeyCodes.VK_LEFT);
		simulateCellMouseClick(1, 0, 1);
		assertEquals("=A2", cellEditor.getMathField().getText());
	}

	@Test
	@Issue("APPS-8098")
	void testClickingCellKeepsExpressionBeforeActiveReference() {
		setViewport(new Rectangle(0, 500, 0, 500));
		tabularData.setContent(0, 0, "1");
		tabularData.setContent(1, 1, "2");
		simulateCellMouseClick(3, 0, 2);
		simulateKeyPressInCellEditor(JavaKeyCodes.VK_EQUALS);
		cellEditor.getMathField().insertString("2^3");
		simulateCellMouseClick(0, 0, 1);
		simulateCellMouseClick(1, 1, 1);
		assertEquals("=2^(3)B2", cellEditor.getMathField().getText());
	}

	@Test
	@Issue("APPS-8098")
	void testClickingCellKeepsFactorBeforeReferenceAfterReopen() {
		setViewport(new Rectangle(0, 500, 0, 500));
		tabularData.setContent(0, 0, "1");
		tabularData.setContent(1, 1, "2");
		tabularData.setContent(3, 0, "=2*3 A1");
		simulateCellMouseClick(3, 0, 2);
		simulateCellMouseClick(1, 1, 1);
		assertEquals("=2*3 B2", cellEditor.getMathField().getText());
	}

	@Test
	void testInsertingCellReferenceByDrag() {
		tabularData.setContent(0, 0, "=2");
		simulateCellMouseClick(1, 0, 2);
		simulateKeyPressInCellEditor(JavaKeyCodes.VK_EQUALS);
		Point center = getCenter(0, 0);
		controller.handlePointerDown(center.x, center.y, Modifiers.NONE);
		center = getCenter(0, 1);
		controller.handlePointerMove(center.x, center.y, Modifiers.NONE);
		center = getCenter(0, 2);
		controller.handlePointerMove(center.x, center.y, Modifiers.NONE);
		center = getCenter(0, 3);
		controller.handlePointerUp(center.x, center.y, Modifiers.NONE);
		assertEquals("=A1:D1", cellEditor.getMathField().getText());
	}

	@Test
	void testInsertingCellReferenceByDragBackwards() {
		setViewport(new Rectangle(0, 500, 0, 500));
		tabularData.setContent(0, 3, "=2");
		simulateCellMouseClick(1, 0, 2);
		simulateKeyPressInCellEditor(JavaKeyCodes.VK_EQUALS);
		Point center = getCenter(0, 3);
		controller.handlePointerDown(center.x, center.y, Modifiers.NONE);
		center = getCenter(0, 2);
		controller.handlePointerMove(center.x, center.y, Modifiers.NONE);
		center = getCenter(0, 1);
		controller.handlePointerMove(center.x, center.y, Modifiers.NONE);
		center = getCenter(0, 0);
		controller.handlePointerUp(center.x, center.y, Modifiers.NONE);
		assertEquals("=A1:D1", cellEditor.getMathField().getText());
	}

	@Test
	void testPieChartValidDataHasNoError() {
		tabularData.setContent(0, 0, "1");
		tabularData.setContent(1, 0, "2");
		tabularData.setContent(2, 0, "3");
		selectCells(0, 0, 2, 0);
		controller.createChart(Identifier.PIE_CHART);
		assertEquals("PieChart(A1:A3,(0,0))", chartCommand);
		assertEquals("", chartError);
	}

	@Test
	void testPieChartSkipsInvalidData() {
		tabularData.setContent(0, 0, "1");
		tabularData.setContent(1, 0, "2");
		tabularData.setContent(2, 0, "b");
		tabularData.setContent(3, 0, "3");
		tabularData.setContent(4, 0, "");
		tabularData.setContent(5, 0, "a");
		selectCells(0, 0, 5, 0);
		controller.createChart(Identifier.PIE_CHART);
		assertEquals("PieChart(A1:A6,(0,0))", chartCommand);
		assertEquals("", chartError);
	}

	@Test
	void testPieChartNotEnoughDataError() {
		tabularData.setContent(0, 0, "1");
		selectCells(0, 0, 0, 0);
		controller.createChart(Identifier.PIE_CHART);
		assertEquals("", chartCommand);
		assertEquals("StatsDialog.NoData", chartError);
	}

	@Test
	void testPieChartMultipleColumnError() {
		tabularData.setContent(0, 0, "1");
		tabularData.setContent(0, 1, "2");
		selectCells(0, 0, 0, 1);
		controller.createChart(Identifier.PIE_CHART);
		assertEquals("", chartCommand);
		assertEquals("ChartError.OneColumn", chartError);
	}

	@Test
	void testBarChartValidDataHasNoError() {
		tabularData.setContent(0, 0, "1");
		tabularData.setContent(1, 0, "2");
		tabularData.setContent(2, 0, "3");
		tabularData.setContent(0, 1, "4");
		tabularData.setContent(1, 1, "5");
		tabularData.setContent(2, 1, "6");
		selectCells(0, 0, 2, 1);
		controller.createChart(Identifier.BAR_CHART);
		assertEquals("BarChart(A1:A3,B1:B3)", chartCommand);
		assertEquals("", chartError);
	}

	@Test
	void testBarChartFromTwoDistinctColumns() {
		tabularData.setContent(0, 0, "1");
		tabularData.setContent(1, 0, "2");
		tabularData.setContent(2, 0, "3");
		tabularData.setContent(0, 4, "4");
		tabularData.setContent(1, 4, "5");
		tabularData.setContent(2, 4, "6");
		selectCells(0, 0, 2, 0);
		addCellsToSelection(0, 4, 2, 4);
		controller.createChart(Identifier.BAR_CHART);
		assertEquals("BarChart(A1:A3,E1:E3)", chartCommand);
		assertEquals("", chartError);
	}

	@Test
	void testBarChartNotEnoughDataError() {
		tabularData.setContent(0, 0, "1");
		selectCells(0, 0, 0, 0);
		controller.createChart(Identifier.BAR_CHART);
		assertEquals("", chartCommand);
		assertEquals("StatsDialog.NoData", chartError);
	}

	@Test
	void testBarChartTwoColumnNeededError() {
		tabularData.setContent(0, 0, "1");
		tabularData.setContent(0, 1, "2");
		tabularData.setContent(0, 2, "3");
		selectCells(0, 0, 0, 2);
		controller.createChart(Identifier.BAR_CHART);
		assertEquals("", chartCommand);
		assertEquals("ChartError.TwoColumns", chartError);
	}

	@Test
	void testHistogramValidDataHasNoError() {
		tabularData.setContent(0, 0, "1");
		tabularData.setContent(1, 0, "2");
		tabularData.setContent(2, 0, "3");
		tabularData.setContent(3, 0, "4");
		tabularData.setContent(0, 1, "4");
		tabularData.setContent(1, 1, "5");
		tabularData.setContent(2, 1, "6");
		selectCells(0, 0, 3, 1);
		controller.createChart(Identifier.HISTOGRAM);
		assertEquals("Histogram(A1:A4,B1:B4)", chartCommand);
		assertEquals("", chartError);
	}

	@Test
	void testHistogramFromTwoDistinctColumns() {
		tabularData.setContent(0, 1, "1");
		tabularData.setContent(1, 1, "2");
		tabularData.setContent(2, 1, "3");
		tabularData.setContent(3, 1, "4");
		tabularData.setContent(0, 5, "4");
		tabularData.setContent(1, 5, "5");
		tabularData.setContent(2, 5, "6");
		selectCells(0, 1, 3, 1);
		addCellsToSelection(0, 5, 3, 5);
		controller.createChart(Identifier.HISTOGRAM);
		assertEquals("Histogram(B1:B4,F1:F4)", chartCommand);
		assertEquals("", chartError);
	}

	@Test
	void testHistogramNotEnoughDataError() {
		tabularData.setContent(0, 0, "1");
		selectCells(0, 0, 0, 0);
		controller.createChart(Identifier.HISTOGRAM);
		assertEquals("", chartCommand);
		assertEquals("StatsDialog.NoData", chartError);
	}

	@Test
	void testHistogramTwoColumnNeededError() {
		tabularData.setContent(0, 0, "1");
		tabularData.setContent(0, 1, "2");
		tabularData.setContent(0, 2, "3");
		selectCells(0, 0, 0, 2);
		controller.createChart(Identifier.HISTOGRAM);
		assertEquals("", chartCommand);
		assertEquals("ChartError.TwoColumns", chartError);
	}

	@Test
	void testLineGraphValidDataHasNoError() {
		tabularData.setContent(0, 0, "1");
		tabularData.setContent(1, 0, "2");
		tabularData.setContent(2, 0, "3");
		tabularData.setContent(0, 1, "4");
		tabularData.setContent(1, 1, "5");
		tabularData.setContent(2, 1, "6");
		selectCells(0, 0, 2, 1);
		controller.createChart(Identifier.LINE_CHART);
		assertEquals("LineGraph(A1:A3,B1:B3)", chartCommand);
		assertEquals("", chartError);
	}

	@Test
	void testLineGraphFromTwoDistinctColumns() {
		tabularData.setContent(0, 0, "1");
		tabularData.setContent(1, 0, "2");
		tabularData.setContent(2, 0, "3");
		tabularData.setContent(0, 3, "4");
		tabularData.setContent(1, 3, "5");
		tabularData.setContent(2, 3, "6");
		selectCells(0, 0, 2, 0);
		addCellsToSelection(0, 3, 2, 3);
		controller.createChart(Identifier.LINE_CHART);
		assertEquals("LineGraph(A1:A3,D1:D3)", chartCommand);
		assertEquals("", chartError);
	}

	@Test
	void testLineGraphNotEnoughDataError() {
		tabularData.setContent(0, 0, "1");
		selectCells(0, 0, 0, 0);
		controller.createChart(Identifier.LINE_CHART);
		assertEquals("", chartCommand);
		assertEquals("StatsDialog.NoData", chartError);
	}

	@Test
	void testLineGraphTwoColumnNeededError() {
		tabularData.setContent(0, 0, "1");
		tabularData.setContent(0, 1, "2");
		tabularData.setContent(0, 2, "3");
		selectCells(0, 0, 2, 0);
		controller.createChart(Identifier.LINE_CHART);
		assertEquals("", chartCommand);
		assertEquals("ChartError.TwoColumns", chartError);
	}

	@Test
	void testMultipleLineGraphForMultipleColumn() {
		tabularData.setContent(0, 0, "1");
		tabularData.setContent(1, 0, "2");
		tabularData.setContent(2, 0, "3");
		tabularData.setContent(0, 1, "4");
		tabularData.setContent(1, 1, "5");
		tabularData.setContent(2, 1, "6");
		tabularData.setContent(0, 2, "7");
		tabularData.setContent(1, 2, "8");
		tabularData.setContent(2, 2, "9");
		tabularData.setContent(0, 3, "10");
		tabularData.setContent(1, 3, "11");
		tabularData.setContent(2, 3, "12");
		selectCells(0, 0, 2, 3);
		controller.createChart(Identifier.LINE_CHART);
		assertEquals(
				"LineGraph(A1:A3,B1:B3)LineGraph(A1:A3,C1:C3)LineGraph(A1:A3,D1:D3)", chartCommand);
		assertEquals("", chartError);
	}

	@Test
	@Issue("APPS-6533")
	void testEmptyInputInCellWithoutContent() {
		simulateCellMouseClick(0, 0, 2);
		simulateKeyPressInCellEditor(JavaKeyCodes.VK_ENTER);
		assertNull(controller.contentAt(0, 0));
	}

	@Test
	@Issue("APPS-6533")
	void testEmptyInputInCellWithContent() {
		simulateCellMouseClick(0, 0, 2);
		simulateKeyPressInCellEditor(JavaKeyCodes.VK_1);
		simulateKeyPressInCellEditor(JavaKeyCodes.VK_ENTER);
		assertNotNull(controller.contentAt(0, 0));

		simulateCellMouseClick(0, 0, 2);
		simulateKeyPressInCellEditor(JavaKeyCodes.VK_BACK_SPACE);
		simulateKeyPressInCellEditor(JavaKeyCodes.VK_BACK_SPACE);
		simulateKeyPressInCellEditor(JavaKeyCodes.VK_ENTER);
		assertNull(controller.contentAt(0, 0));
	}

	@Test
	@Issue("APPS-6533")
	void testClickAwayFromEmptyCellShouldntCreateContent() {
		simulateCellMouseClick(0, 0, 2);
		simulateCellMouseClick(0, 1, 1);
		assertNull(controller.contentAt(0, 0));
	}

	@Issue("APPS-6703")
	@Test
	void testCut() {
		tabularData.setContent(0, 0, "1");
		tabularData.setContent(1, 0, "2");

		// test code path without selection (see impl of cutCells)
		controller.cutCells(0, 0);
		assertNull(controller.contentAt(0, 0));

		// test code path with selection (see impl of cutCells)
		simulateCellMouseClick(1, 0, 1);
		controller.cutCells(1, 0);
		assertNull(controller.contentAt(1, 0));
	}

	@Issue("APPS-6742")
	@Test
	void testCut2() {
		tabularData.setContent(0, 0, "1");
		tabularData.setContent(1, 0, "2");

		// click into column A header to select entire column
		simulateCellMouseClick(-1, 0, 1);
		assertEquals(new TabularRange(-1, 0), controller.getLastSelection().getRange());

		controller.cutCells(0, 0); // should not cause index out of bounds exception
		assertNull(controller.contentAt(0, 0));
	}

	// Editor cell/range references

	@ParameterizedTest
	@CsvSource(
			delimiterString = "->",
			value = {
				"=AA1                               -> AA1",
				"=A1+$A$2+AA1+$AB100                -> A1,$A$2,AA1,$AB100",
				"=SUM(A1:A10)+10                    -> A1:A10",
				"=SUM(A1:A5)+SUM(A1:C1)+SUM(A1:B2)  -> A1:A5,A1:C1,A1:B2",
				"=SUM(SUM(A1:A10),B1)               -> A1:A10,B1",
			})
	void testCellRangeReferences(String cellContent, String expectedReferences) {
		tabularData.setContent(0, 1, cellContent);
		simulateCellMouseClick(0, 1, 2);
		List<SpreadsheetReference> expectedRanges = List.of(expectedReferences.split(",")).stream()
				.map(SpreadsheetReferenceParsing::parseReference)
				.collect(Collectors.toList());
		List<SpreadsheetReference> actualRanges = controller.getEditorCellReferences();
		assertEquals(expectedRanges, actualRanges);
	}

	@ParameterizedTest
	@ValueSource(strings = {"A1", "$A$1", "+A1:A3"})
	void testCellRangeReferencesButNotAFormula(String cellContent) {
		tabularData.setContent(0, 1, cellContent);
		simulateCellMouseClick(0, 1, 2);
		List<SpreadsheetReference> actualRanges = controller.getEditorCellReferences();
		assertNull(actualRanges);
	}

	@Test
	void testCurrentCellReference1() {
		tabularData.setContent(0, 1, "=SUM(A1:A10)");
		simulateCellMouseClick(0, 1, 2);

		// note: "<x>" denotes currentField.arguments[currentOffset]

		// SequenceNode[=, FnAPPLY[SequenceNode[S, U, M], SequenceNode[A, 1, :, A, 1, 0]]<>]
		assertNull(controller.getCurrentEditorCellReference());

		simulateKeyPressInCellEditor(JavaKeyCodes.VK_LEFT);
		// SequenceNode[A, 1, :, A, 1, 0<>]
		SpreadsheetReference range = new SpreadsheetReference(
				new SpreadsheetCellReference(0, 0), new SpreadsheetCellReference(9, 0));
		assertEquals(range, controller.getCurrentEditorCellReference());

		simulateKeyPressInCellEditor(JavaKeyCodes.VK_LEFT);
		// SequenceNode[A, 1, :, A, 1, <0>]
		assertEquals(range, controller.getCurrentEditorCellReference());

		simulateKeyPressInCellEditor(JavaKeyCodes.VK_RIGHT);
		simulateKeyPressInCellEditor(JavaKeyCodes.VK_RIGHT);
		assertNull(controller.getCurrentEditorCellReference());
	}

	@Test
	void testCurrentCellReference2() {
		tabularData.setContent(0, 1, "=SUM(A1:A10)");
		simulateCellMouseClick(0, 1, 2);

		// note: "<x>" denotes currentField.arguments[currentOffset]

		simulateKeyPressInCellEditor(JavaKeyCodes.VK_HOME);
		// SequenceNode[<=>, FnAPPLY[SequenceNode[S, U, M], SequenceNode[A, 1, :, A, 1, 0]]]
		assertNull(controller.getCurrentEditorCellReference());

		simulateKeyPressInCellEditor(JavaKeyCodes.VK_RIGHT);
		// SequenceNode[=, <FnAPPLY[SequenceNode[S, U, M], SequenceNode[A, 1, :, A, 1, 0]]>]
		assertNull(controller.getCurrentEditorCellReference());

		simulateKeyPressInCellEditor(JavaKeyCodes.VK_RIGHT);
		// SequenceNode[<S>, U, M]
		assertNull(controller.getCurrentEditorCellReference());
	}

	@Test
	void testCurrentCellReference3() {
		tabularData.setContent(0, 1, "=SUM(SUM(A1:A10),B1)");
		simulateCellMouseClick(0, 1, 2);

		// note: "<x>" denotes currentField.arguments[currentOffset]

		simulateKeyPressInCellEditor(JavaKeyCodes.VK_HOME);
		// SequenceNode[<=>, FnAPPLY[SequenceNode[S, U, M],
		//   SequenceNode[FnAPPLY[SequenceNode[S, U, M], SequenceNode[A, 1, :, A, 1, 0]], ,, B, 1]]]
		assertNull(controller.getCurrentEditorCellReference());

		for (int i = 0; i < 11; i++) {
			simulateKeyPressInCellEditor(JavaKeyCodes.VK_RIGHT);
		}
		// SequenceNode[<A>, 1, :, A, 1, 0]
		SpreadsheetReference range = new SpreadsheetReference(
				new SpreadsheetCellReference(0, 0), new SpreadsheetCellReference(9, 0));
		assertEquals(range, controller.getCurrentEditorCellReference());
	}

	@Test
	void testStyleShiftRow() {
		spreadsheetStyling.setBackgroundColor(GColor.GREEN, List.of(new TabularRange(2, 3)));
		controller.deleteRowAt(1);
		assertEquals(GColor.GREEN, spreadsheetStyling.getBackgroundColor(1, 3, null));
		assertNull(spreadsheetStyling.getBackgroundColor(2, 3, null));
		controller.insertRowAt(1, true);
		assertEquals(GColor.GREEN, spreadsheetStyling.getBackgroundColor(2, 3, null));
	}

	@Test
	void testStyleShiftColumn() {
		spreadsheetStyling.setBackgroundColor(GColor.GREEN, List.of(new TabularRange(2, 3)));
		controller.deleteColumnAt(1);
		assertEquals(GColor.GREEN, spreadsheetStyling.getBackgroundColor(2, 2, null));
		assertNull(spreadsheetStyling.getBackgroundColor(2, 3, null));
		controller.insertColumnAt(1, true);
		assertEquals(GColor.GREEN, spreadsheetStyling.getBackgroundColor(2, 3, null));
	}

	@ParameterizedTest
	@CsvSource(
			delimiterString = ":",
			value = {"mean:<List of x>:<List of y>", "mean::"})
	void testCommandArgumentsSelection(String cmd, String placeholder1, String placeholder2) {
		setViewport(new Rectangle(0, 500, 0, 500));
		tabularData.setContent(0, 0, "1");
		tabularData.setContent(1, 0, "2");
		tabularData.setContent(2, 0, "3");
		tabularData.setContent(0, 1, "4");
		tabularData.setContent(1, 1, "5");
		tabularData.setContent(2, 1, "6");
		simulateCellMouseClick(3, 0, 2);
		simulateKeyPressInCellEditor(JavaKeyCodes.VK_EQUALS);
		if (placeholder1 != null) {
			cellEditor.getMathField().insertString(cmd + "(");
			PlaceholderNode node1 = new PlaceholderNode(placeholder1);
			PlaceholderNode node2 = new PlaceholderNode(placeholder2);
			EditorState editorState = cellEditor.getMathField().getEditorState();
			editorState.addArgument(node1);
			editorState.addArgument(node2);
		} else {
			cellEditor.getMathField().insertString(cmd + "(");
		}

		Point center = getCenter(0, 0);
		controller.handlePointerDown(center.x, center.y, Modifiers.NONE);
		center = getCenter(1, 0);
		controller.handlePointerMove(center.x, center.y, Modifiers.NONE);
		center = getCenter(2, 0);
		controller.handlePointerUp(center.x, center.y, Modifiers.NONE);
		simulateKeyPressInCellEditor(JavaKeyCodes.VK_COMMA);
		center = getCenter(0, 1);
		controller.handlePointerDown(center.x, center.y, Modifiers.NONE);
		center = getCenter(1, 1);
		controller.handlePointerMove(center.x, center.y, Modifiers.NONE);
		center = getCenter(2, 1);
		controller.handlePointerUp(center.x, center.y, Modifiers.NONE);
		assertEquals("=mean(A1:A3,B1:B3)", cellEditor.getMathField().getText());
	}

	@Test
	void testSelectingFirstCellWhenSpreadsheetAppears() {
		controller.handleOnViewAppear();
		assertEquals(new TabularRange(0, 0), controller.getLastSelection().getRange());
	}

	@Test
	@Issue("APPS-7518")
	void testSelectingCellReadsDescription() {
		addCellDescriptionBuilderAndAccessibilityDelegate(controller, tabularData);
		tabularData.setContent(1, 1, "42");
		controller.selectCell(1, 1, false, false);
		assertEquals(List.of("42 B2"), accessibilityAnnouncements);
	}

	@Test
	@Issue("APPS-7518")
	void testSelectingEmptyCellReadsCellName() {
		addCellDescriptionBuilderAndAccessibilityDelegate(controller, tabularData);
		controller.selectCell(0, 0, false, false);
		assertEquals(List.of("A1"), accessibilityAnnouncements);
	}

	@Test
	@Issue("APPS-7518")
	void testSelectingMultipleCellsDoesNotReadDescription() {
		addCellDescriptionBuilderAndAccessibilityDelegate(controller, tabularData);
		controller.select(new TabularRange(0, 0, 1, 1), false, false);
		assertTrue(accessibilityAnnouncements.isEmpty());
	}

	@Test
	@Issue("APPS-7518")
	void testMovingLeftFromFirstColumnReadsNoMoreCells() {
		addCellDescriptionBuilderAndAccessibilityDelegate(controller, tabularData);
		controller.selectCell(0, 0, false, false);
		accessibilityAnnouncements.clear();
		controller.moveLeft(false);
		assertEquals(List.of("No more cells."), accessibilityAnnouncements);
	}

	@Test
	@Issue("APPS-7518")
	void testMovingRightAtMaxColumnsReadsNoMoreCells() {
		TestTabularData maxColumns = new TestTabularData(5, Spreadsheet.MAX_COLUMNS);
		SpreadsheetController cappedController = createControllerWithDimensions(maxColumns);
		addCellDescriptionBuilderAndAccessibilityDelegate(cappedController, maxColumns);

		cappedController.selectCell(0, Spreadsheet.MAX_COLUMNS - 1, false, false);
		accessibilityAnnouncements.clear();
		cappedController.moveRight(false);
		assertEquals(List.of("No more cells."), accessibilityAnnouncements);
	}

	@Test
	@Issue("APPS-7518")
	void testMovingDownAddsRowAndReadsNewCell() {
		addCellDescriptionBuilderAndAccessibilityDelegate(controller, tabularData);
		controller.selectCell(99, 0, false, false);
		accessibilityAnnouncements.clear();
		controller.moveDown(false);
		assertEquals(List.of("A101"), accessibilityAnnouncements);
	}

	@Test
	@Issue("APPS-7518")
	void testSwitchingToEditModeReadsCellEditorContent() {
		addCellDescriptionBuilderAndAccessibilityDelegate(controller, tabularData);
		tabularData.setContent(1, 1, "42");
		controller.selectCell(1, 1, false, false);
		accessibilityAnnouncements.clear();
		controller.handleKeyPressed(JavaKeyCodes.VK_ENTER, "", Modifiers.NONE);
		assertEquals(List.of("42"), accessibilityAnnouncements);
	}

	@Test
	@Issue("APPS-7518")
	void testSwitchingToEditModeReadsEmptyCellEditorContent() {
		addCellDescriptionBuilderAndAccessibilityDelegate(controller, tabularData);
		controller.selectCell(0, 0, false, false);
		accessibilityAnnouncements.clear();
		controller.handleKeyPressed(JavaKeyCodes.VK_ENTER, "", Modifiers.NONE);
		assertEquals(List.of("Empty cell"), accessibilityAnnouncements);
	}

	// Helpers

	private void setViewport(Rectangle viewport) {
		this.viewport = viewport;
		controller.setViewport(viewport);
	}

	private void fakeLeftArrowPress() {
		controller.handleKeyPressed(37, "", Modifiers.NONE);
	}

	private void fakeUpArrowPress() {
		controller.handleKeyPressed(38, "", Modifiers.NONE);
	}

	private void fakeRightArrowPress() {
		controller.handleKeyPressed(39, "", Modifiers.NONE);
	}

	private void fakeDownArrowPress() {
		controller.handleKeyPressed(40, "", Modifiers.NONE);
	}

	private void fillCells(TabularRange range) {
		range.forEach((row, column) -> tabularData.setContent(row, column, "1"));
	}

	private void simulateCellMouseClick(int row, int column, int nrClicks) {
		SpreadsheetTestHelpers.simulateCellMouseClick(controller, row, column, nrClicks);
	}

	private Point getCenter(int row, int column) {
		return SpreadsheetTestHelpers.getCellCenter(controller, row, column);
	}

	/**
	 * Simulates a key press in the cell editor's underlying MathField.
	 * Note: Depending on the key code, onKeyTyped needs to be invoked or not. Currently,
	 * only the ranges "a".."z", "A".."Z", "0".."9", as well as the symbols "=" and ","
	 * will trigger onKeyTyped. You may need to extend these ranges and symbols.
	 * @param keyCode See {@link JavaKeyCodes}
	 */
	private void simulateKeyPressInCellEditor(int keyCode) {
		MathFieldInternal mathField = cellEditor.getMathField();
		KeyEvent keyEvent = new KeyEvent(keyCode, 0, (char) keyCode, KeyEvent.KeyboardType.EXTERNAL);
		mathField.onKeyPressed(keyEvent);
		if ((keyCode >= JavaKeyCodes.VK_A && keyCode <= JavaKeyCodes.VK_Z)
				|| (keyCode >= JavaKeyCodes.VK_0 && keyCode <= JavaKeyCodes.VK_9)
				|| keyCode == JavaKeyCodes.VK_EQUALS
				|| keyCode == JavaKeyCodes.VK_COMMA) {
			mathField.onKeyTyped(keyEvent);
		}
		mathField.onKeyReleased(keyEvent);
	}

	private void simulateKeyPressInCellEditor(char keyChar) {
		MathFieldInternal mathField = cellEditor.getMathField();
		KeyEvent keyEvent = new KeyEvent(0, 0, keyChar, KeyEvent.KeyboardType.EXTERNAL);
		mathField.onKeyPressed(keyEvent);
		mathField.onKeyTyped(keyEvent);
		mathField.onKeyReleased(keyEvent);
	}

	private void selectCells(int fromRow, int fromColumn, int toRow, int toColumn) {
		controller.select(new TabularRange(fromRow, fromColumn, toRow, toColumn), false, false);
	}

	private void addCellsToSelection(int fromRow, int fromColumn, int toRow, int toColumn) {
		controller.select(new TabularRange(fromRow, fromColumn, toRow, toColumn), false, true);
	}

	private int getSelectedRow() {
		if (controller.getLastSelection() != null) {
			TabularRange range = controller.getLastSelection().getRange();
			return range.getFromRow();
		}
		return -1;
	}

	private int getSelectedColumn() {
		if (controller.getLastSelection() != null) {
			TabularRange range = controller.getLastSelection().getRange();
			return range.getFromColumn();
		}
		return -1;
	}

	/**
	 * Adds a cell description builder and the accessibility delegate. Used for certain tests.
	 * @param controller Spreadsheet controller
	 * @param tabularData (Test)TabularData
	 */
	private void addCellDescriptionBuilderAndAccessibilityDelegate(
			SpreadsheetController controller, TabularData<String> tabularData) {
		LocalizationCommonUTF localization = new LocalizationCommonUTF(2);
		controller.setCellDescriptionBuilder(
				new SpreadsheetCellDescriptionBuilder(tabularData, localization));
		controller.setExpressionReader(ScreenReader.getExpressionReader(app));
		controller.setAccessibilityDelegate(accessibilityAnnouncements::add);
	}

	// -- SpreadsheetControlsDelegate --

	@Override
	public @NonNull SpreadsheetCellEditor getCellEditor() {
		return cellEditor;
	}

	@Override
	public void showContextMenu(@NonNull List<ContextMenuItem> items, @NonNull Point point) {
		// Not needed
	}

	@Override
	public void hideContextMenu() {
		// Not needed
	}

	@Override
	public ClipboardInterface getClipboard() {
		return clipboard;
	}

	@Override
	public void showAutoCompleteSuggestions(@NonNull String input, @NonNull Rectangle editorBounds) {
		autoCompleteShown = true;
		autoCompleteSearchPrefix = input;
	}

	@Override
	public void hideAutoCompleteSuggestions() {
		autoCompleteShown = false;
		receivedKeys.clear();
	}

	@Override
	public boolean isAutoCompleteSuggestionsVisible() {
		return autoCompleteShown;
	}

	@Override
	public boolean handleKeyPressForAutoComplete(int keyCode) {
		if (autoCompleteShown
				&& (keyCode == JavaKeyCodes.VK_LEFT
						|| keyCode == JavaKeyCodes.VK_RIGHT
						|| keyCode == JavaKeyCodes.VK_UP
						|| keyCode == JavaKeyCodes.VK_DOWN
						|| keyCode == JavaKeyCodes.VK_ENTER
						|| keyCode == JavaKeyCodes.VK_ESCAPE)) {
			receivedKeys.add(keyCode);
			return true;
		}
		return false;
	}

	@Override
	public void showSnackbar(@NonNull String messageKey) {
		this.chartError = messageKey;
	}

	@Override
	public void showProperties(@NonNull List<@NonNull String> objects) {
		// not needed in tests
	}

	@Override
	public boolean canShowProperties() {
		return true;
	}

	// -- SpreadsheetConstructionDelegate --

	@Override
	public void createPieChart(@NonNull TabularData<?> data, @NonNull TabularRange range) {
		chartCommand = ChartBuilder.getPieChartCommand(data, range);
	}

	@Override
	public void createBarChart(@NonNull TabularData<?> data, @NonNull List<TabularRange> ranges) {
		chartCommand = ChartBuilder.getBarChartCommand(data, ranges);
	}

	@Override
	public void createHistogram(@NonNull TabularData<?> data, @NonNull List<TabularRange> ranges) {
		chartCommand = ChartBuilder.getHistogramCommand(data, ranges);
	}

	@Override
	public void createLineGraph(TabularData<?> data, TabularRange range) {
		StringBuilder strBuilder = new StringBuilder();
		for (int col = range.getFromColumn() + 1; col <= range.getToColumn(); col++) {
			strBuilder.append(ChartBuilder.getLineGraphCommand(data, range, col));
		}

		chartCommand = strBuilder.toString();
	}

	@Override
	public void createLineGraph(TabularData<?> data, List<TabularRange> ranges) {
		chartCommand = ChartBuilder.getLineGraphCommand(data, ranges);
	}

	@Override
	public void createBoxPlot(@NonNull TabularData<?> data, @NonNull List<TabularRange> ranges) {
		chartCommand = ChartBuilder.getBoxPlotCommand(data, ranges);
	}
}
