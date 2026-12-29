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

import java.util.ArrayList;

import org.geogebra.common.kernel.Construction;
import org.geogebra.common.kernel.arithmetic.NumberValue;
import org.geogebra.common.kernel.geos.GeoAngle;
import org.geogebra.common.kernel.geos.GeoAngle.AngleStyle;
import org.geogebra.common.kernel.geos.GeoElement;
import org.geogebra.common.kernel.geos.GeoList;
import org.geogebra.common.kernel.geos.GeoNumeric;

/**
 * Mean, variance, sum, sum of squares, standard deviation of a list adapted
 * from AlgoListMin to replace AlgoMean, AlgoSum
 *
 * @author Michael Borcherds
 * @version 2008-02-18
 */
public abstract class AlgoStats1D extends AlgoElement {

	private final GeoList geoList; // data
	private final GeoList geoList2; // frequencies
	private final GeoNumeric Truncate; // input
	private final GeoNumeric result; // output

	private final int stat;

	protected static final int STATS_MEAN = 0;
	protected static final int STATS_VARIANCE = 1;
	protected static final int STATS_SIGMAX = 2;
	protected static final int STATS_SIGMAXX = 3;
	protected static final int STATS_SD = 4;
	protected static final int STATS_PRODUCT = 5;
	protected static final int STATS_SXX = 6;
	protected static final int STATS_SAMPLE_VARIANCE = 7;
	protected static final int STATS_SAMPLE_SD = 8;
	protected static final int STATS_MEAN_ABSOLUTE_DEVIATION = 9;

	public AlgoStats1D(Construction cons, GeoList geoList, int stat) {
		this(cons, geoList, null, null, stat);
	}

	public AlgoStats1D(Construction cons, GeoList geoList, GeoList geoList2, int stat) {
		this(cons, geoList, geoList2, null, stat);
	}

	/**
	 * @param cons
	 *            construction
	 * @param geoList
	 *            input list
	 * @param geoList2
	 *            frequencies
	 * @param truncate
	 *            truncate index
	 * @param stat
	 *            stat type
	 */
	protected AlgoStats1D(
			Construction cons, GeoList geoList, GeoList geoList2, GeoNumeric truncate, int stat) {
		super(cons);
		this.geoList = geoList;
		this.geoList2 = geoList2;
		this.stat = stat;
		this.Truncate = truncate;

		if (geoList.size() > 0 && geoList.get(0).isAngle()) {
			result = new GeoAngle(cons);

			// allow unbounded angles (from ggb44). This could break old files
			// (unlikely)
			((GeoAngle) result).setAngleStyle(AngleStyle.UNBOUNDED);
		} else {
			result = new GeoNumeric(cons);
		}

		setInputOutput();
		compute();
	}

	@Override
	protected void setInputOutput() {
		if (geoList.wasDefinedWithCurlyBrackets()) {
			ArrayList<GeoElement> inputList = new ArrayList<>();
			inputList.add(geoList);
			if (geoList2 != null) {
				inputList.add(geoList2);
			}
			if (Truncate != null) {
				inputList.add(Truncate);
			}

			input = new GeoElement[inputList.size()];
			inputList.toArray(input);
			inputList.clear();
		} else {
			input = geoList.elements().toArray(GeoElement[]::new);
		}

		setOnlyOutput(result);
		setDependencies(); // done by AlgoElement
	}

	public GeoNumeric getResult() {
		return result;
	}

	@Override
	public final void compute() {
		if (!geoList.isDefined()) {
			result.setUndefined();
			return;
		}

		if (geoList2 != null) {
			if (!geoList2.isDefined()
					// return undefined if we can't use number * freq or
					// midpoint * freq
					|| !(geoList.size() == geoList2.size() || geoList.size() == geoList2.size() + 1)) {
				result.setUndefined();
				return;
			}
		}

		// eg SigmaXX[{1, 2, 3}, {2, 4, 8}]
		// Sum[{1, 2, 3}, {2, 4, 8}]
		// Product[{1, 2, 3}, {2, 4, 8}]

		int truncate;
		double size = geoList.size();

		if (Truncate != null) {
			if (!Truncate.isDefined()) {
				// this change is done for AlgoProduct,
				// and is probably useful for AlgoSum and other algos too
				result.setUndefined();
				return;
			}
			truncate = (int) Truncate.getDouble();
			if (truncate == 0) {
				result.setValue(0);
				return;
			}
			if (truncate < 1 || truncate > size) {
				result.setUndefined();
				return;
			}
			size = truncate; // truncate the list
		}

		if (size == 0) {
			switch (stat) {
				case STATS_SIGMAX:
				case STATS_SIGMAXX:
					result.setValue(0);
					return;
				case STATS_PRODUCT:
					result.setValue(1);
					return;
				default:
					result.setUndefined();
					return;
			}
		}

		double sumVal = 0;
		double sumSquares = 0;
		double product = 1;
		double sumFreq = 0;
		double frequency;
		boolean useMidpoint = false;
		double n;

		// list of numbers only, no frequencies
		if (geoList2 == null) {
			double val;
			for (int i = 0; i < size; i++) {
				GeoElement geo = geoList.get(i);
				if (geo instanceof NumberValue) {
					val = geo.evaluateDouble();
					sumVal += val;
					sumSquares += val * val;
					product *= val;
				} else {
					result.setUndefined();
					return;
				}
			}

			n = size;
		}

		// list of numbers with list of frequencies
		else {
			// if the number list is a list of classes, then we must use a
			// midpoint
			useMidpoint = geoList.size() == geoList2.size() + 1;
			size = useMidpoint ? size - 1 : size;

			double val;
			double val_by_freq;
			for (int i = 0; i < size; i++) {
				GeoElement geo = geoList.get(i);
				GeoElement geoFreq = geoList2.get(i);
				if (!(geo instanceof NumberValue) || !(geoFreq instanceof NumberValue)) {
					result.setUndefined();
					return;
				}

				val = geo.evaluateDouble();

				// compute midpoint value if needed
				if (useMidpoint) {
					GeoElement geo2 = geoList.get(i + 1);
					if (!(geo2 instanceof NumberValue)) {
						result.setUndefined();
						return;
					}
					val = (val + geo2.evaluateDouble()) / 2;
				}

				frequency = geoFreq.evaluateDouble();

				// handle bad frequency
				if (frequency < 0) {
					result.setUndefined();
					return;
				}

				val_by_freq = val * frequency;
				sumVal += val_by_freq;
				sumSquares += val * val_by_freq;
				sumFreq += frequency;
				product *= Math.pow(val, frequency);
			}

			n = sumFreq;
		}

		double mu = sumVal / n;
		double var;
		switch (stat) {
			default:
				result.setValue(Double.NaN);
				break;
			case STATS_MEAN_ABSOLUTE_DEVIATION:
				double sumAbsoluteDeviation = 0;
				if (geoList2 == null) {
					double val;
					for (int i = 0; i < size; i++) {
						GeoElement geo = geoList.get(i);
						val = geo.evaluateDouble();
						sumAbsoluteDeviation += Math.abs(mu - val);
					}
				}
				// list of numbers with list of frequencies
				else {

					double val;
					for (int i = 0; i < size; i++) {
						GeoElement geo = geoList.get(i);
						GeoElement geoFreq = geoList2.get(i);

						val = geo.evaluateDouble();

						// compute midpoint value if needed
						if (useMidpoint) {
							GeoElement geo2 = geoList.get(i + 1);
							val = (val + geo2.evaluateDouble()) / 2;
						}

						frequency = geoFreq.evaluateDouble();

						// handle bad frequency
						if (frequency < 0) {
							result.setUndefined();
							return;
						}

						sumAbsoluteDeviation += Math.abs(mu - val) * frequency;
					}
				}

				result.setValue(sumAbsoluteDeviation / n);
				break;
			case STATS_MEAN:
				result.setValue(mu);
				break;
			case STATS_SD:
				var = sumSquares / n - mu * mu;
				result.setValue(Math.sqrt(var));
				break;
			case STATS_SAMPLE_SD:
				var = (sumSquares - sumVal * sumVal / n) / (n - 1);
				result.setValue(Math.sqrt(var));
				break;
			case STATS_VARIANCE:
				var = sumSquares / n - mu * mu;
				result.setValue(var);
				break;
			case STATS_SAMPLE_VARIANCE:
				var = (sumSquares - sumVal * sumVal / n) / (n - 1);
				result.setValue(var);
				break;
			case STATS_SXX:
				var = sumSquares - sumVal * sumVal / n;
				result.setValue(var);
				break;
			case STATS_SIGMAX:
				result.setValue(sumVal);
				break;
			case STATS_SIGMAXX:
				result.setValue(sumSquares);
				break;
			case STATS_PRODUCT:
				result.setValue(product);
				break;
		}
	}
}
