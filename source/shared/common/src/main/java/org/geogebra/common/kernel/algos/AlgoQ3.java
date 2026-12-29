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

package org.geogebra.common.kernel.algos;

import java.util.Arrays;

import org.geogebra.common.kernel.Construction;
import org.geogebra.common.kernel.arithmetic.NumberValue;
import org.geogebra.common.kernel.commands.Commands;
import org.geogebra.common.kernel.geos.GeoElement;
import org.geogebra.common.kernel.geos.GeoList;
import org.geogebra.common.kernel.geos.GeoNumeric;

/**
 * Sort a list. Adapted from AlgoSort
 *
 * @author Michael Borcherds
 * @version 2008-02-16
 */
public class AlgoQ3 extends AlgoElement {

	private final GeoList inputList; // input
	private final GeoList freqList; // input
	private final GeoNumeric Q3; // output

	/**
	 * @param cons
	 *            construction
	 * @param inputList
	 *            raw data
	 */
	public AlgoQ3(Construction cons, GeoList inputList) {
		this(cons, inputList, null);
	}

	/**
	 * @param cons
	 *            construction
	 * @param inputList
	 *            data
	 * @param freqList
	 *            frequencies
	 */
	public AlgoQ3(Construction cons, GeoList inputList, GeoList freqList) {
		super(cons);
		this.inputList = inputList;
		this.freqList = freqList;

		Q3 = new GeoNumeric(cons);

		setInputOutput();
		compute();
	}

	@Override
	public Commands getClassName() {
		return Commands.Q3;
	}

	@Override
	protected void setInputOutput() {

		if (freqList == null) {
			input = new GeoElement[1];
			input[0] = inputList;
		} else {
			input = new GeoElement[2];
			input[0] = inputList;
			input[1] = freqList;
		}

		setOnlyOutput(Q3);
		setDependencies(); // done by AlgoElement
	}

	/**
	 * @return result
	 */
	public GeoNumeric getQ3() {
		return Q3;
	}

	@Override
	public final void compute() {

		int size = inputList.size();
		if (!inputList.isDefined() || size < 2) {
			Q3.setUndefined();
			return;
		}

		// ========================================
		// CASE 1: raw data
		// ========================================

		if (freqList == null) {
			double[] sortList = new double[size];

			// copy inputList into an array
			for (int i = 0; i < size; i++) {
				GeoElement geo = inputList.get(i);
				if (geo instanceof NumberValue) {
					sortList[i] = geo.evaluateDouble();
				} else {
					Q3.setUndefined();
					return;
				}
			}

			// do the sorting
			Arrays.sort(sortList);

			switch (size % 4) {
				case 0:
					Q3.setValue((sortList[3 * size / 4 - 1] + sortList[(3 * size + 4) / 4 - 1]) / 2);
					break;
				case 1:
					Q3.setValue((sortList[(3 * size + 1) / 4 - 1] + sortList[(3 * size + 5) / 4 - 1]) / 2);
					break;
				case 2:
					Q3.setValue(sortList[(3 * size + 2) / 4 - 1]);
					break;
				default:
					Q3.setValue(sortList[(3 * size + 3) / 4 - 1]);
					break;
			}

		}

		// ================================================
		// CASE 2: data from value/frequency lists
		// ================================================
		else if (inputList.size() == freqList.size()) {

			if (!freqList.isDefined() || (inputList.size() != freqList.size())) {
				Q3.setUndefined();
				return;
			}

			for (int i = 0; i < freqList.size(); i++) {
				if (!(freqList.get(i) instanceof NumberValue) || freqList.get(i).evaluateDouble() < 0) {
					Q3.setUndefined();
					return;
				}
			}

			for (int i = 0; i < inputList.size(); i++) {
				if (!(inputList.get(i) instanceof NumberValue)) {
					Q3.setUndefined();
					return;
				}
			}

			// extract value and frequency arrays
			Object[] obj = AlgoMedian.convertValueFreqListToArrays(inputList, freqList);
			Double[] v = (Double[]) obj[0];
			Integer[] f = (Integer[]) obj[1];
			int n = (Integer) obj[2];

			// check we have at least two data values
			if (n < 2) {
				Q3.setUndefined();
				return;
			}

			switch (n % 4) {
				case 0:
					Q3.setValue((AlgoMedian.getValueAt(3 * n / 4 - 1, v, f)
									+ AlgoMedian.getValueAt((3 * n + 4) / 4 - 1, v, f))
							/ 2);
					break;
				case 1:
					Q3.setValue((AlgoMedian.getValueAt((3 * n + 1) / 4 - 1, v, f)
									+ AlgoMedian.getValueAt((3 * n + 5) / 4 - 1, v, f))
							/ 2);
					break;
				case 2:
					Q3.setValue(AlgoMedian.getValueAt((3 * n + 2) / 4 - 1, v, f));
					break;
				default:
					Q3.setValue(AlgoMedian.getValueAt((3 * n + 3) / 4 - 1, v, f));
					break;
			}
		}
	}
}
