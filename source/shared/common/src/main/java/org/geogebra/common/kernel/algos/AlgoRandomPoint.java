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

import org.geogebra.common.kernel.Construction;
import org.geogebra.common.kernel.SetRandomValue;
import org.geogebra.common.kernel.commands.Commands;
import org.geogebra.common.kernel.geos.GeoElement;
import org.geogebra.common.kernel.geos.GeoNumberValue;
import org.geogebra.common.kernel.geos.GeoPoint;
import org.geogebra.common.kernel.kernelND.GeoElementND;
import org.geogebra.common.kernel.kernelND.GeoPointND;

/**
 * Random point
 *
 * @author Rrubaa
 */
public class AlgoRandomPoint extends AlgoElement implements SetRandomValue {
	// input
	private final GeoNumberValue a;
	private final GeoNumberValue b;
	private final GeoNumberValue c;
	private final GeoNumberValue d;
	private final GeoPoint M; // output

	/**
	 * @param cons
	 *            construction
	 * @param a
	 *            x min
	 * @param b
	 *            x max
	 * @param c
	 *            y min
	 * @param d
	 *            y max
	 */
	public AlgoRandomPoint(
			Construction cons, GeoNumberValue a, GeoNumberValue b, GeoNumberValue c, GeoNumberValue d) {
		super(cons);
		this.a = a;
		this.b = b;
		this.c = c;
		this.d = d;
		M = new GeoPoint(cons);

		setInputOutput();
		compute();
	}

	@Override
	public Commands getClassName() {
		return Commands.RandomPointIn;
	}

	@Override
	protected void setInputOutput() {
		input = new GeoElement[4];
		input[0] = a.toGeoElement();
		input[1] = b.toGeoElement();
		input[2] = c.toGeoElement();
		input[3] = d.toGeoElement();

		super.setOnlyOutput(M);
		setDependencies(); // done by AlgoElement
	}

	/**
	 * @return random point M
	 */
	public GeoPoint getPoint() {
		return M;
	}

	@Override
	public final void compute() {

		double aNum = a.getDouble();
		double bNum = b.getDouble();
		double cNum = c.getDouble();
		double dNum = d.getDouble();

		if (input[0].isDefined()
				&& input[1].isDefined()
				&& input[2].isDefined()
				&& input[3].isDefined()
				&& !Double.isInfinite(aNum)
				&& !Double.isNaN(aNum)
				&& !Double.isInfinite(bNum)
				&& !Double.isNaN(bNum)
				&& !Double.isInfinite(cNum)
				&& !Double.isNaN(cNum)
				&& !Double.isInfinite(dNum)
				&& !Double.isNaN(dNum)) {

			double p = aNum + (bNum - aNum) * kernel.randomNumberGenerator.getRandomNumber();
			double q = cNum + (dNum - cNum) * kernel.randomNumberGenerator.getRandomNumber();
			getPoint().setCoords(p, q, 1.0);
		} else {
			M.setUndefined();
		}
	}

	@Override
	public boolean setRandomValue(GeoElementND val) {
		if (val instanceof GeoPointND) {
			GeoPointND pt = (GeoPointND) val;
			if (pt.getInhomX() < b.getDouble()
					&& pt.getInhomX() > a.getDouble()
					&& pt.getInhomY() < d.getDouble()
					&& pt.getInhomY() > c.getDouble()) {
				M.setCoords(pt.getCoords(), false);
				return true;
			}
		}
		return false;
	}
}
