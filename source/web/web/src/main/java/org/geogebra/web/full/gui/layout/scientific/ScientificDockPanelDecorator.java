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

package org.geogebra.web.full.gui.layout.scientific;

import org.geogebra.common.gui.AccessibilityGroup;
import org.geogebra.web.full.gui.layout.DockPanelDecorator;
import org.geogebra.web.full.gui.view.algebra.AlgebraViewW;
import org.geogebra.web.full.util.StickyTable;
import org.geogebra.web.html5.gui.BaseWidgetFactory;
import org.geogebra.web.html5.gui.GeoGebraFrameW;
import org.geogebra.web.html5.gui.util.Dom;
import org.geogebra.web.html5.gui.view.button.StandardButton;
import org.geogebra.web.html5.gui.zoompanel.FocusableWidget;
import org.geogebra.web.html5.main.AppW;
import org.gwtproject.event.dom.client.MouseDownEvent;
import org.gwtproject.event.dom.client.TouchStartEvent;
import org.gwtproject.user.client.ui.FlowPanel;
import org.gwtproject.user.client.ui.Panel;
import org.gwtproject.user.client.ui.Widget;

/**
 * Adds the scientific header to AV panel.
 */
public final class ScientificDockPanelDecorator implements DockPanelDecorator {

	// TODO to find out where is this come from.
	public static final int TAB_HEIGHT_DIFFERENCE = 40;
	public static final int TABLE_HEIGHT_DIFFERENCE = 64;
	private static final int PADDING = 48;
	private static final int MAX_SHEET_WIDTH = 800;
	private FlowPanel main;
	private Widget tableTab;
	private Widget algebraTab;
	private AppW app;
	private StandardButton defFuncBtn;

	@Override
	public Panel decorate(Widget algebraTab, Panel algebraPanel, AppW appW) {
		this.algebraTab = algebraTab;
		this.app = appW;
		main = new FlowPanel();
		main.setWidth("100%");
		main.add(algebraPanel);
		main.addStyleName("algebraPanel");
		algebraTab.setStyleName("scientific");
		return buildAndStylePanel();
	}

	private Panel buildAndStylePanel() {
		FlowPanel panel = new FlowPanel();
		stylePanel(panel);
		panel.add(main);
		main.addStyleName("algebraPanelScientific");

		ScientificScrollHandler scrollController = new ScientificScrollHandler(app, panel);
		panel.addDomHandler(scrollController, MouseDownEvent.getType());
		panel.addBitlessDomHandler(scrollController, TouchStartEvent.getType());
		return panel;
	}

	private static void stylePanel(Panel panel) {
		panel.setHeight("100%");
	}

	@Override
	public void onResize(AlgebraViewW algebraView, int offsetHeight) {
		GeoGebraFrameW frame = app.getAppletFrame();
		toggleSmallScreen(main, frame.shouldHaveSmallScreenLayout());
	}

	private void toggleSmallScreen(Widget w, boolean smallScreen) {
		Dom.toggleClass(w, "algebraPanelScientificSmallScreen", "panelScientificDefaults", smallScreen);
		Dom.toggleClass(algebraTab, "scientific", !smallScreen);
	}

	@Override
	public void resizeTable(int tabHeight, StickyTable<?> table) {
		if (table != null) {
			table.setHeight(getTableHeight(tabHeight));
		}
		tableTab.setHeight((tabHeight + TAB_HEIGHT_DIFFERENCE) + "px");
		toggleSmallScreen(tableTab, false);
	}

	private int getTableHeight(int tableHeight) {
		return app.getAppletFrame().isKeyboardShowing()
				? getTabHeight(tableHeight)
				: tableHeight - TABLE_HEIGHT_DIFFERENCE;
	}

	@Override
	public void resizeTableSmallScreen(int tabHeight, StickyTable<?> table) {
		resizeTable(tabHeight, table);
		toggleSmallScreen(tableTab, true);
	}

	@Override
	public void setLabels() {
		if (defFuncBtn != null) {
			defFuncBtn.setLabel(app.getLocalization().getMenu("DefineFunctions"));
		}
	}

	@Override
	public boolean hasShadedColumns() {
		return false;
	}

	@Override
	public int getAlgebraViewWidth(int panelInnerWidth) {
		if (app.getAppletFrame().shouldHaveSmallScreenLayout()) {
			return panelInnerWidth;
		}
		if (panelInnerWidth > MAX_SHEET_WIDTH + PADDING) {
			return MAX_SHEET_WIDTH;
		}
		return panelInnerWidth - PADDING;
	}

	@Override
	public void decorateTableTab(Widget tab, StickyTable<?> table) {
		tableTab = tab;
		tab.addStyleName("panelScientificDefaults");
		table.addStyleName("scientific");
		table.getElement().setTabIndex(0);
		new FocusableWidget(AccessibilityGroup.TABLE_OF_VALUES, null, table) {
			@Override
			protected void focus(Widget btn) {
				table.selectFirstCell();
			}
		}.attachTo(app);

		defFuncBtn = BaseWidgetFactory.INSTANCE.newOutlinedButton(
				app.getLocalization().getMenu("DefineFunctions"));
		table.getButtonHolder().add(defFuncBtn);
		defFuncBtn.setTabIndex(0);
		defFuncBtn.addFastClickHandler((event) -> table.openDefineFunctions());
		new FocusableWidget(AccessibilityGroup.DEFINE_FUNCTIONS, null, defFuncBtn).attachTo(app);
	}

	@Override
	public int getTabHeight(int tabHeight) {
		return tabHeight - TAB_HEIGHT_DIFFERENCE;
	}
}
