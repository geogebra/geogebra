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

package org.geogebra.common.main.settings;

import java.util.ArrayList;

import org.geogebra.common.gui.view.data.DataAnalysisModel;
import org.geogebra.common.gui.view.data.DataDisplayModel.PlotType;
import org.geogebra.common.kernel.statistics.Regression;

/**
 * Settings for DA view.
 */
public class DataAnalysisSettings {
	private final ArrayList<String> items = new ArrayList<>();
	private String frequencies = null;
	private int mode = DataAnalysisModel.MODE_ONEVAR;
	private Regression regression = Regression.NONE;
	private PlotType plotType1 = null;
	private PlotType plotType2 = null;

	/**
	 * @param ranges
	 *            selected range
	 */
	public void addItem(String ranges) {
		items.add(ranges);
	}

	public void setFrequencies(String frequency) {
		frequencies = frequency;
	}

	/**
	 * Update mode and reset plot types.
	 *
	 * @param mode
	 *            app mode
	 */
	public void setMode(int mode) {
		if (mode != this.mode) {
			plotType1 = null;
			plotType2 = null;
		}
		this.mode = mode;
	}

	/**
	 * @return items
	 */
	public ArrayList<String> getItems() {
		return items;
	}

	public String getFrequencies() {
		return frequencies;
	}

	/**
	 * @return app mode
	 */
	public int getMode() {
		return mode;
	}

	/**
	 * @param i
	 *            plot panel
	 * @param plotType
	 *            plot type
	 */
	public void setPlotType(int i, PlotType plotType) {
		if (i == 0) {
			this.plotType1 = plotType;
		} else {
			this.plotType2 = plotType;
		}
	}

	/**
	 * @param regression
	 *            regression type
	 */
	public void setRegression(Regression regression) {
		this.regression = regression;
	}

	/**
	 * @return regression type
	 */
	public Regression getRegression() {
		return regression;
	}

	/**
	 * @param i
	 *            index
	 * @param fallback
	 *            fallback
	 * @return plot type or fallback if not set
	 */
	public PlotType getPlotType(int i, PlotType fallback) {
		PlotType ret = i == 0 ? plotType1 : plotType2;
		return ret == null ? fallback : ret;
	}

	/***
	 * nullifies the items list and the frequencies string
	 */
	public void reset() {
		items.clear();
		frequencies = null;
	}
}
