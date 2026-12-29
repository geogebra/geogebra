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

package org.geogebra.common.gui.view.data;

import org.apache.commons.math3.stat.StatUtils;
import org.apache.commons.math3.stat.descriptive.SummaryStatistics;
import org.geogebra.common.kernel.geos.GeoList;
import org.geogebra.common.main.App;
import org.geogebra.common.main.Localization;
import org.geogebra.common.util.debug.Log;

/**
 * Extension of StatTable that displays summary statistics for two data sets.
 * The two data sets are taken from the current collection of data provided by a
 * MultiVar StatDialog. JComboBoxes for choosing data sets are embedded in the
 * table.
 *
 * @author G. Sturr
 *
 */
public class TwoVarStatModel {
	protected Localization loc;

	private final Integer[] selectedDataIndex = {0, 1};
	private boolean isPairedData = false;

	private double mean1;
	private double mean2;
	private double sd1;
	private double sd2;
	private double sdDifference;
	private double meanDifference;
	private long n1;
	private long n2;
	private final TwoVarStatListener listener;

	/**
	 * UI delegate for this model.
	 */
	public interface TwoVarStatListener {

		/**
		 * @param value value
		 * @param row row
		 * @param col column
		 */
		void setValueAt(String value, int row, int col);

		/**
		 * @param value value
		 * @param row row
		 * @param col column
		 */
		void setValueAt(double value, int row, int col);

		/**
		 * @return selected data
		 */
		GeoList getDataSelected();

		/**
		 * Clear the table.
		 */
		void clear();
	}

	/**
	 * @param app
	 *            application
	 * @param isPairedData
	 *            whether data is paired
	 * @param listener
	 *            change listener
	 */
	public TwoVarStatModel(App app, boolean isPairedData, TwoVarStatListener listener) {

		this.loc = app.getLocalization();
		this.isPairedData = isPairedData;
		this.listener = listener;
	}

	/**
	 * @param isPairedData
	 *            whether data is paired
	 */
	public void setPairedData(boolean isPairedData) {
		this.isPairedData = isPairedData;
	}

	/**
	 * @return null (no row names needed)
	 */
	public String[] getRowNames() {
		return null;
	}

	/**
	 * @return localized column names
	 */
	public String[] getColumnNames() {
		String[] names = {
			" ",
			loc.getMenu("Mean"),
			loc.getMenu("SampleStandardDeviation.short"),
			loc.getMenu("Length.short")
		};
		return names;
	}

	/**
	 * @return number of rows
	 */
	public int getRowCount() {
		if (isPairedData) {
			return 3;
		}
		return 2;
	}

	/**
	 * @return number of columns
	 */
	public int getColumnCount() {
		return getColumnNames().length;
	}

	public Integer[] getSelectedDataIndex() {
		return selectedDataIndex;
	}

	/**
	 * Update and notify the UI
	 */
	public void update() {
		updateStat();
		updateDifferences();
	}

	private void updateStat() {
		// get the sample data statistics; if error clear the table and exit
		boolean ok = evaluateSampleData();
		if (!ok) {
			listener.clear();
			return;
		}

		// load table with the sample statistics
		listener.setValueAt(mean1, 0, 1);
		listener.setValueAt(sd1, 0, 2);
		listener.setValueAt(n1, 0, 3);
		listener.setValueAt(mean2, 1, 1);
		listener.setValueAt(sd2, 1, 2);
		listener.setValueAt(n2, 1, 3);
	}

	private void updateDifferences() {
		if (!isPairedData) {
			return;
		}

		// get the sample data statistics; if error (e.g. unequal sizes) clear
		// the table and exit
		boolean ok = evaluatePairedDifferences();
		if (!ok) {
			listener.clear();
			return;
		}
		// load paired difference statistics into the next row
		listener.setValueAt(loc.getMenu("Differences"), 2, 0);
		listener.setValueAt(meanDifference, 2, 1);
		listener.setValueAt(sdDifference, 2, 2);
		listener.setValueAt(n1, 2, 3);
	}

	/**
	 * @return index of the first selected data variable
	 */
	public int getSelectedDataIndex0() {
		return selectedDataIndex[0];
	}

	/**
	 * @return index of the second selected data variable
	 */
	public int getSelectedDataIndex1() {
		return selectedDataIndex[1];
	}

	private boolean evaluatePairedDifferences() {

		try {
			// get the sample data

			GeoList dataCollection = listener.getDataSelected();

			GeoList dataList1 = (GeoList) dataCollection.get(selectedDataIndex[0]);
			double[] sample1 = DataAnalysisController.getValueArray(dataList1);
			SummaryStatistics stats1 = new SummaryStatistics();
			for (int i = 0; i < sample1.length; i++) {
				stats1.addValue(sample1[i]);
			}

			GeoList dataList2 = (GeoList) dataCollection.get(selectedDataIndex[1]);
			double[] sample2 = DataAnalysisController.getValueArray(dataList2);
			SummaryStatistics stats2 = new SummaryStatistics();
			for (int i = 0; i < sample2.length; i++) {
				stats2.addValue(sample2[i]);
			}

			// exit if sample sizes are unequal
			if (stats1.getN() != stats2.getN()) {
				return false;
			}

			// get statistics
			meanDifference = StatUtils.meanDifference(sample1, sample2);
			sdDifference = Math.sqrt(StatUtils.varianceDifference(sample1, sample2, meanDifference));

		} catch (Exception e) {
			Log.debug(e);
			return false;
		}

		return true;
	}

	private boolean evaluateSampleData() {

		try {
			// get the sample data
			GeoList dataCollection = listener.getDataSelected();

			GeoList dataList1 = (GeoList) dataCollection.get(selectedDataIndex[0]);
			double[] sample1 = DataAnalysisController.getValueArray(dataList1);
			SummaryStatistics stats1 = new SummaryStatistics();
			for (int i = 0; i < sample1.length; i++) {
				stats1.addValue(sample1[i]);
			}

			GeoList dataList2 = (GeoList) dataCollection.get(selectedDataIndex[1]);
			double[] sample2 = DataAnalysisController.getValueArray(dataList2);
			SummaryStatistics stats2 = new SummaryStatistics();
			for (int i = 0; i < sample2.length; i++) {
				stats2.addValue(sample2[i]);
			}

			mean1 = stats1.getMean();
			sd1 = stats1.getStandardDeviation();
			n1 = stats1.getN();
			mean2 = stats2.getMean();
			sd2 = stats2.getStandardDeviation();
			n2 = stats2.getN();

		} catch (Exception e) {
			Log.debug(e);
			return false;
		}

		return true;
	}

	/**
	 * @param idx selected data index for the first dropdown
	 */
	public void setSelectedDataIndex0(int idx) {
		selectedDataIndex[0] = idx;
	}

	/**
	 * @param idx selected data index for the second dropdown
	 */
	public void setSelectedDataIndex1(int idx) {
		selectedDataIndex[1] = idx;
	}
}
