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

package org.geogebra.desktop.spreadsheet;

import java.awt.Color;
import java.awt.Container;
import java.awt.Dimension;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.event.ActionEvent;
import java.awt.event.KeyEvent;
import java.awt.event.KeyListener;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.awt.event.MouseMotionAdapter;
import java.awt.event.WindowAdapter;
import java.awt.event.WindowEvent;
import java.io.IOException;
import java.net.URISyntaxException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Paths;
import java.util.List;

import javax.swing.AbstractAction;
import javax.swing.Box;
import javax.swing.BoxLayout;
import javax.swing.JFrame;
import javax.swing.JLabel;
import javax.swing.JMenuItem;
import javax.swing.JPanel;
import javax.swing.JPopupMenu;
import javax.swing.JScrollBar;
import javax.swing.OverlayLayout;
import javax.swing.border.BevelBorder;

import org.geogebra.common.jre.headless.AppCommon;
import org.geogebra.common.jre.headless.LocalizationCommon;
import org.geogebra.common.spreadsheet.core.ClipboardInterface;
import org.geogebra.common.spreadsheet.core.ContextMenuItem;
import org.geogebra.common.spreadsheet.core.ContextMenuItem.ActionableItem;
import org.geogebra.common.spreadsheet.core.Modifiers;
import org.geogebra.common.spreadsheet.core.Spreadsheet;
import org.geogebra.common.spreadsheet.core.SpreadsheetCellDataSerializer;
import org.geogebra.common.spreadsheet.core.SpreadsheetCellEditor;
import org.geogebra.common.spreadsheet.core.SpreadsheetControlsDelegate;
import org.geogebra.common.spreadsheet.kernel.DefaultSpreadsheetCellDataSerializer;
import org.geogebra.common.spreadsheet.kernel.DefaultSpreadsheetCellProcessor;
import org.geogebra.common.util.CommandSyntaxLookupImpl;
import org.geogebra.common.util.MouseCursor;
import org.geogebra.common.util.SyntaxAdapterImpl;
import org.geogebra.common.util.debug.Log;
import org.geogebra.common.util.shape.Point;
import org.geogebra.common.util.shape.Rectangle;
import org.geogebra.desktop.awt.AwtFactoryD;
import org.geogebra.desktop.awt.GGraphics2DD;
import org.geogebra.desktop.euclidian.CursorMap;
import org.geogebra.editor.desktop.MathFieldD;
import org.geogebra.editor.share.editor.MathFieldInternal;
import org.jspecify.annotations.NonNull;

import com.himamis.retex.renderer.desktop.FactoryProviderDesktop;

public class SpreadsheetDemo {

	/**
	 * @param args commandline arguments
	 */
	public static void main(String[] args) {
		try {
			JFrame frame = new JFrame("spreadsheet");
			Dimension preferredSize = new Dimension(800, 600);
			frame.setPreferredSize(preferredSize);
			AppCommon appCommon = new AppCommon(new LocalizationCommon(3), new AwtFactoryD());
			appCommon.forceSpreadsheetEnabled = true;
			Spreadsheet spreadsheet = appCommon.getSpreadsheet();
			if (spreadsheet == null) {
				return;
			}
			FactoryProviderDesktop.setInstance(new FactoryProviderDesktop());

			spreadsheet.setWidthForColumns(60, 0, 10);
			spreadsheet.setHeightForRows(20, 0, 10);

			spreadsheet.setWidthForColumns(90, 2, 4);
			spreadsheet.setHeightForRows(40, 3, 5);
			SpreadsheetPanel spreadsheetPanel = new SpreadsheetPanel(spreadsheet, appCommon, frame);
			/*appCommon.getGgbApi().evalCommand(String.join("\n", "C4=7", "C5=8",
			"A1=4", "B2=true", "B3=Button()", "B4=sqrt(x)"));*/
			appCommon.setXML(readDemoFile(), true);
			spreadsheetPanel.setPreferredSize(preferredSize);
			initParentPanel(frame, spreadsheetPanel);
			spreadsheet.setViewport(spreadsheetPanel.getViewport());

			frame.setVisible(true);
			frame.setSize(preferredSize);
		} catch (Throwable t) {
			Log.debug(t);
		}
	}

	private static String readDemoFile() throws URISyntaxException, IOException {
		return Files.readString(
				Paths.get(SpreadsheetDemo.class.getResource("spreadsheet.xml").toURI()),
				StandardCharsets.UTF_8);
	}

	private static void initParentPanel(JFrame frame, SpreadsheetPanel spreadsheetPanel) {
		JPanel scrollPanel = new JPanel();
		scrollPanel.setLayout(new BoxLayout(scrollPanel, BoxLayout.Y_AXIS));

		JPanel topBar = new JPanel();
		topBar.setBackground(Color.lightGray);
		topBar.setPreferredSize(new Dimension(800, 30));
		topBar.add(new JLabel("(Click here to clear selection)"));
		topBar.addMouseListener(new MouseAdapter() {
			@Override
			public void mouseClicked(MouseEvent e) {
				spreadsheetPanel.spreadsheet.clearSelection();
				frame.repaint();
			}
		});

		JPanel spreadsheetContainer = new JPanel();
		JScrollBar verticalScrollBar = new JScrollBar();
		JScrollBar horizontalScrollBar = new JScrollBar(JScrollBar.HORIZONTAL);
		spreadsheetContainer.setLayout(new BoxLayout(spreadsheetContainer, BoxLayout.X_AXIS));
		spreadsheetContainer.add(spreadsheetPanel);
		spreadsheetContainer.add(verticalScrollBar);
		scrollPanel.add(topBar);
		scrollPanel.add(spreadsheetContainer);
		scrollPanel.add(horizontalScrollBar);

		Container contentPane = frame.getContentPane();
		contentPane.setPreferredSize(new Dimension(800, 600));
		contentPane.setLayout(new OverlayLayout(contentPane));
		contentPane.add(scrollPanel);
		spreadsheetPanel.editorOverlay = new JPanel();
		spreadsheetPanel.editorOverlay.setPreferredSize(new Dimension(800, 600));
		spreadsheetPanel.editorOverlay.setLayout(null);
		contentPane.add(spreadsheetPanel.editorOverlay);
		spreadsheetPanel.editorOverlay.add(spreadsheetPanel.editorBox);

		verticalScrollBar.addAdjustmentListener(evt -> {
			spreadsheetPanel.scrollY = evt.getValue() * 10;
			spreadsheetPanel.spreadsheet.setViewport(spreadsheetPanel.getViewport());
			frame.repaint();
		});
		horizontalScrollBar.addAdjustmentListener(evt -> {
			spreadsheetPanel.scrollX = evt.getValue() * 10;
			spreadsheetPanel.spreadsheet.setViewport(spreadsheetPanel.getViewport());
			frame.repaint();
		});
		frame.addWindowListener(new WindowAdapter() {
			@Override
			@SuppressWarnings("PMD.DoNotTerminateVM")
			public void windowClosing(WindowEvent e) {
				System.exit(0);
			}
		});
	}

	private static final class SpreadsheetPanel extends JPanel {
		private final Spreadsheet spreadsheet;
		private final MathFieldD mathField;
		private final Box editorBox = Box.createHorizontalBox();
		private final JPopupMenu contextMenu = new JPopupMenu();
		private JPanel editorOverlay;

		private int scrollX;
		private int scrollY;

		private SpreadsheetPanel(Spreadsheet spreadsheet, AppCommon app, JFrame frame) {
			this.spreadsheet = spreadsheet;
			this.mathField = new MathFieldD(new SyntaxAdapterImpl(app.getKernel()), editorBox::repaint);
			mathField
					.getInternal()
					.getInputController()
					.setCommandSyntaxLookup(new CommandSyntaxLookupImpl(app));
			editorBox.setBorder(new BevelBorder(BevelBorder.RAISED));
			editorBox.add(mathField);
			mathField.setBounds(0, 0, 200, 200);
			editorBox.setAlignmentX(0);
			editorBox.setAlignmentY(0);

			addMouseListener(new MouseAdapter() {
				@Override
				public void mouseReleased(MouseEvent event) {
					spreadsheet.handlePointerUp(event.getX(), event.getY(), getModifiers(event));
					repaint();
				}

				@Override
				public void mousePressed(MouseEvent event) {
					spreadsheet.handlePointerDown(event.getX(), event.getY(), getModifiers(event));
					repaint();
				}
			});
			addMouseMotionListener(new MouseMotionAdapter() {
				@Override
				public void mouseMoved(MouseEvent e) {
					MouseCursor cursor = spreadsheet.getCursor(e.getX(), e.getY());
					setCursor(CursorMap.get(cursor));
				}

				@Override
				public void mouseDragged(MouseEvent e) {
					spreadsheet.handlePointerMove(e.getX(), e.getY(), getModifiers(e));
					repaint();
				}
			});
			setFocusable(true);
			addKeyListener(new KeyListener() {
				@Override
				public void keyTyped(KeyEvent e) {
					// key press only
				}

				@Override
				public void keyPressed(KeyEvent e) {
					spreadsheet.handleKeyPressed(e.getKeyCode(), e.getKeyChar() + "", getModifiers(e));
					repaint();
				}

				@Override
				public void keyReleased(KeyEvent e) {
					// key press only
				}
			});

			spreadsheet.setControlsDelegate(new SpreadsheetControlsDelegate<>() {

				private final SpreadsheetCellEditor editor = new DesktopSpreadsheetCellEditor(frame, app);

				private final ClipboardInterface clipboard = new ClipboardD();

				@Override
				public @NonNull SpreadsheetCellEditor getCellEditor() {
					return editor;
				}

				@Override
				public void showContextMenu(@NonNull List<ContextMenuItem> items, @NonNull Point position) {
					contextMenu.show(
							editorOverlay, (int) Math.round(position.x), (int) Math.round(position.y));
					contextMenu.removeAll();
					for (ContextMenuItem item : items) {
						String localizationKey = item.getLocalizationKey();
						JMenuItem btn = new JMenuItem(localizationKey);
						if (item instanceof ActionableItem) {
							ActionableItem actionableItem = (ActionableItem) item;
							btn.setAction(new AbstractAction() {
								@Override
								public void actionPerformed(ActionEvent e) {
									actionableItem.performAction();
								}
							});
						}
						contextMenu.add(btn);
					}
					contextMenu.setVisible(true);
					frame.revalidate();
				}

				@Override
				public void hideContextMenu() {
					contextMenu.setVisible(false);
				}

				@Override
				public ClipboardInterface getClipboard() {
					return clipboard;
				}

				@Override
				public void showAutoCompleteSuggestions(
						@NonNull String input, @NonNull Rectangle editorBounds) {
					// Not needed
				}

				@Override
				public void hideAutoCompleteSuggestions() {
					// Not needed
				}

				@Override
				public boolean isAutoCompleteSuggestionsVisible() {
					return false;
				}

				@Override
				public boolean handleKeyPressForAutoComplete(int keyCode) {
					return false;
				}

				@Override
				public void showSnackbar(@NonNull String messageKey) {
					// Not needed
				}

				@Override
				public void showProperties(@NonNull List<@NonNull Object> objects) {
					// not needed
				}

				@Override
				public boolean canShowProperties() {
					return true;
				}
			});
		}

		private Modifiers getModifiers(MouseEvent event) {
			return new Modifiers(
					event.isAltDown(), event.isControlDown(), event.isShiftDown(), event.getButton() == 3);
		}

		private Modifiers getModifiers(KeyEvent event) {
			return new Modifiers(
					event.isAltDown(),
					event.isControlDown() || event.isMetaDown(), // looks like Meta == Cmd on Mac
					event.isShiftDown(),
					false);
		}

		private Rectangle getViewport() {
			return new Rectangle(scrollX, scrollX + 500, scrollY, scrollY + 400);
		}

		@Override
		public void paint(Graphics graphics) {
			super.paint(graphics);
			GGraphics2DD graphics1 = new GGraphics2DD((Graphics2D) graphics);
			spreadsheet.draw(graphics1);
		}

		private class DesktopSpreadsheetCellEditor implements SpreadsheetCellEditor {

			private final JFrame frame;
			private final AppCommon app;

			DesktopSpreadsheetCellEditor(JFrame frame, AppCommon app) {
				this.frame = frame;
				this.app = app;
			}

			@Override
			public double getFittingContentWidth() {
				return mathField.getPreferredSize().width;
			}

			@Override
			public void show(
					@NonNull Rectangle editorBounds, @NonNull Rectangle viewport, int textAlignment) {
				if (!frame.getContentPane().isAncestorOf(editorBox)) {
					frame.getContentPane().add(editorBox);
				}
				updatePosition(editorBounds, viewport);
				editorBox.setVisible(true);
				mathField.requestViewFocus();
			}

			@Override
			public void updatePosition(@NonNull Rectangle editorBounds, @NonNull Rectangle viewport) {
				java.awt.Point locationInWindow = getParent().getLocation();
				editorBox.setBounds(
						(int) editorBounds.getMinX() + locationInWindow.x,
						(int) editorBounds.getMinY() + locationInWindow.y,
						(int) editorBounds.getWidth(),
						(int) editorBounds.getHeight());
				mathField.setBounds(0, 0, (int) editorBounds.getWidth(), (int) editorBounds.getHeight());
			}

			@Override
			public void hide() {
				editorBox.setVisible(false);
				requestFocus();
				frame.getContentPane().repaint();
			}

			@Override
			public @NonNull MathFieldInternal getMathField() {
				return mathField.getInternal();
			}

			@Override
			public @NonNull DefaultSpreadsheetCellProcessor getCellProcessor() {
				return new DefaultSpreadsheetCellProcessor(app.getKernel().getAlgebraProcessor());
			}

			@Override
			public @NonNull SpreadsheetCellDataSerializer getCellDataSerializer() {
				return new DefaultSpreadsheetCellDataSerializer();
			}
		}
	}
}
