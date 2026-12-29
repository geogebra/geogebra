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

package org.geogebra.common.kernel.advanced;

import org.geogebra.common.kernel.CircularDefinitionException;
import org.geogebra.common.kernel.Construction;
import org.geogebra.common.kernel.algos.AlgoElement;
import org.geogebra.common.kernel.commands.Commands;
import org.geogebra.common.kernel.geos.GeoElement;
import org.geogebra.common.kernel.geos.GeoText;
import org.geogebra.common.kernel.kernelND.GeoPointND;
import org.geogebra.common.util.debug.Log;

/**
 * Algorithm for vertical text
 *
 * @author Michael
 */
public class AlgoVerticalText extends AlgoElement {

	private final GeoText text; // output
	private final GeoText args; // input
	private final GeoPointND startPoint; // optional input
	private GeoPointND startPointCopy;

	private final StringBuilder sb = new StringBuilder();

	/**
	 * Creates new algo for vertical text
	 *
	 * @param cons
	 *            construction
	 * @param label
	 *            label for output
	 * @param args
	 *            input text
	 */
	public AlgoVerticalText(Construction cons, String label, GeoText args) {
		this(cons, args, null);
		text.setLabel(label);
	}

	/**
	 * Creates new unlabeled algo for vertical text
	 *
	 * @param cons
	 *            construction
	 * @param args
	 *            input text
	 */
	public AlgoVerticalText(Construction cons, GeoText args) {
		this(cons, args, null);
	}

	/**
	 * Creates new algo for vertical text, with fixed position point
	 *
	 * @param cons
	 *            construction
	 * @param label
	 *            label for output
	 * @param args
	 *            input text
	 * @param position
	 *            corner
	 */
	public AlgoVerticalText(Construction cons, String label, GeoText args, GeoPointND position) {
		this(cons, args, position);
		text.setLabel(label);
	}

	/**
	 * Creates new unlabeled algo for vertical text, with fixed position point
	 *
	 * @param cons
	 *            construction
	 * @param args
	 *            input text
	 * @param position
	 *            corner
	 */
	public AlgoVerticalText(Construction cons, GeoText args, GeoPointND position) {
		super(cons);

		this.args = args;
		this.startPoint = position;

		text = new GeoText(cons);
		text.setIsTextCommand(true); // stop editing as text

		// set startpoint
		if (startPoint != null) {
			startPointCopy = (GeoPointND) startPoint.copyInternal(cons);

			try {
				text.setStartPoint(startPointCopy);
			} catch (CircularDefinitionException e) {
				Log.debug(e);
			}
			text.setAlwaysFixed(true); // disable dragging if p != null
		}

		setInputOutput();
		compute();
	}

	@Override
	public Commands getClassName() {
		return Commands.VerticalText;
	}

	@Override
	protected void setInputOutput() {
		input = new GeoElement[1];
		input[0] = args;
		args.addTextDescendant(text);
		if (startPoint == null) {
			input = new GeoElement[1];
			input[0] = args;

		} else {
			input = new GeoElement[2];
			input[0] = args;
			input[1] = startPoint.toGeoElement();
		}

		setOnlyOutput(text);
		setDependencies(); // done by AlgoElement
	}

	/**
	 * @return resulting text
	 */
	public GeoText getResult() {
		return text;
	}

	@Override
	public final void compute() {
		if (!args.isDefined() || (startPoint != null && !startPoint.isDefined())) {
			text.setTextString("");
			return;
		}

		sb.setLength(0);
		AlgoRotateText.appendRotatedText(sb, args, 90);

		text.setTextString(sb.toString());
		text.setLaTeX(true, false);

		// update startpoint position of text
		if (startPointCopy != null) {
			startPointCopy.setCoords(startPoint.getCoordsInD3(), false);
		}
	}

	@Override
	public boolean isLaTeXTextCommand() {
		return true;
	}
}
