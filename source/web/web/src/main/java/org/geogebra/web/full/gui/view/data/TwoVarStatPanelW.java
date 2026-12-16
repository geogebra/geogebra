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

package org.geogebra.web.full.gui.view.data;

import org.geogebra.common.gui.view.data.TwoVarStatModel;
import org.geogebra.common.gui.view.data.TwoVarStatModel.TwoVarStatListener;
import org.geogebra.common.kernel.geos.GeoList;
import org.geogebra.common.main.Localization;
import org.geogebra.web.html5.gui.util.LayoutUtilW;
import org.geogebra.web.html5.main.AppW;
import org.gwtproject.user.client.ui.FlowPanel;
import org.gwtproject.user.client.ui.Label;
import org.gwtproject.user.client.ui.ListBox;

/**
 * Extension of StatTable that displays summary statistics for two data sets.
 * The two data sets are taken from the current collection of data provided by a
 * MultiVar StatDialog. JComboBoxes for choosing data sets are embedded in the
 * table.
 *
 * @author G. Sturr
 *
 */
public final class TwoVarStatPanelW extends StatTableW implements TwoVarStatListener {
	private final AppW app;
	private final DataAnalysisViewW statDialog;
	private final StatDataTable statTable;
	private final TwoVarStatModel model;
	private final TwoVarInferencePanelW listener;

	/**
	 * @param app
	 *            application
	 * @param statDialog
	 *            statistics dialog
	 * @param isPairedData
	 *            whether to use paired data
	 * @param listener
	 *            listener
	 */
	public TwoVarStatPanelW(
			AppW app,
			DataAnalysisViewW statDialog,
			boolean isPairedData,
			TwoVarInferencePanelW listener) {
		super();
		model = new TwoVarStatModel(app, isPairedData, this);
		this.app = app;
		this.statDialog = statDialog;
		statTable = getTable();
		this.listener = listener;

		setTable(isPairedData);
	}

	/**
	 * Update the table.
	 *
	 * @param isPairedData
	 *            whether to use paired data
	 */
	public void setTable(boolean isPairedData) {

		model.setPairedData(isPairedData);
		setStatTable(
				model.getRowCount(), model.getRowNames(), model.getColumnCount(), model.getColumnNames());

		// create an array of data titles for the table cell comboboxes
		// the array includes and extra element to store the combo box label
		String[] titles = statDialog.getDataTitles();
		Localization loc = app.getLocalization();
		createListBoxCell(0, 0, loc.getMenu("Sample1"), titles, model.getSelectedDataIndex0());
		createListBoxCell(1, 0, loc.getMenu("Sample2"), titles, model.getSelectedDataIndex1());
	}

	private void createListBoxCell(
			final int row, final int col, String title, String[] items, int selectedIdx) {
		Label label = new Label(title);
		final ListBox listBox = new ListBox();
		for (String item : items) {
			listBox.addItem(item);
		}

		listBox.addChangeHandler(event -> {
			int idx = listBox.getSelectedIndex();
			listboxChange(row, idx);
		});

		listBox.setSelectedIndex(selectedIdx);

		FlowPanel p = new FlowPanel();
		p.add(LayoutUtilW.panelRow(label, listBox));
		getTable().setWidget(row, col, p);
	}

	/**
	 * Update model when a listbox in given row changes.
	 *
	 * @param row
	 *            row
	 * @param idx
	 *            selected index
	 */
	private void listboxChange(int row, int idx) {
		if (row == 0) {
			model.setSelectedDataIndex0(idx);
		} else {
			model.setSelectedDataIndex1(idx);
		}
		updatePanel();
		listener.updatePanel();
	}

	/**
	 * Recompute model and update UI.
	 */
	public void updatePanel() {
		model.update();
	}

	@Override
	public void setValueAt(String value, int row, int col) {
		statTable.setValueAt(value, row, col);
	}

	@Override
	public void setValueAt(double value, int row, int col) {
		statTable.setValueAt(statDialog.format(value), row, col);
	}

	@Override
	public GeoList getDataSelected() {
		return statDialog.getController().getDataSelected();
	}

	/**
	 * @return selected rows
	 */
	public Integer[] getSelectedDataIndex() {
		return model.getSelectedDataIndex();
	}
}
