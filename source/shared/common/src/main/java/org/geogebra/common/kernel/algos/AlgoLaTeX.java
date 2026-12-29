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
import org.geogebra.common.kernel.StringTemplate;
import org.geogebra.common.kernel.arithmetic.ExpressionNode;
import org.geogebra.common.kernel.arithmetic.ExpressionValue;
import org.geogebra.common.kernel.commands.Commands;
import org.geogebra.common.kernel.geos.GeoBoolean;
import org.geogebra.common.kernel.geos.GeoCasCell;
import org.geogebra.common.kernel.geos.GeoElement;
import org.geogebra.common.kernel.geos.GeoText;
import org.geogebra.common.kernel.geos.HasSymbolicMode;

/**
 * Returns a description of a GeoElement as a GeoText in LaTeX format.
 *
 * @author Markus
 */
public class AlgoLaTeX extends AlgoElement {

	private final GeoElement geo; // input
	private final GeoBoolean substituteVars;
	private final GeoBoolean showName;
	private final GeoText text; // output

	/**
	 * @param cons
	 *            construction
	 * @param label
	 *            label
	 * @param geo
	 *            element to be printed as LaTeX
	 * @param substituteVars
	 *            whether to show value rather than definition
	 * @param showName
	 *            whether to append left hand side of the definition
	 */
	public AlgoLaTeX(
			Construction cons,
			String label,
			GeoElement geo,
			GeoBoolean substituteVars,
			GeoBoolean showName) {
		super(cons);
		this.geo = geo;
		this.substituteVars = substituteVars;
		this.showName = showName;
		text = new GeoText(cons);
		text.setLaTeX(true, false);

		if (geo instanceof HasSymbolicMode) {
			if (((HasSymbolicMode) geo).isSymbolicMode()) {
				text.setSymbolicMode(true, false);
			}
		}
		if (substituteVars == null) {
			text.setIsTextCommand(true);
		}
		setInputOutput(); // for AlgoElement

		// compute value of dependent number
		compute();
		text.setLabel(label);

		// set sans-serif LaTeX default
		text.setSerifFont(false);
	}

	/**
	 * @param cons
	 *            construction
	 * @param label
	 *            output label
	 * @param geo
	 *            element to be printed
	 */
	public AlgoLaTeX(Construction cons, String label, GeoElement geo) {
		this(cons, label, geo, null, null);
	}

	@Override
	public Commands getClassName() {
		return Commands.LaTeX;
	}

	// for AlgoElement
	@Override
	protected void setInputOutput() {

		ArrayList<GeoElement> geos = new ArrayList<>();
		geos.add(geo);
		if (substituteVars != null) {
			geos.add(substituteVars);
		}
		if (showName != null) {
			geos.add(showName);
		}
		if (geo.isGeoText()) {
			((GeoText) geo).addTextDescendant(text);
		}
		input = new GeoElement[geos.size()];
		for (int i = 0; i < input.length; i++) {
			input[i] = geos.get(i);
		}

		setOnlyOutput(text);
		setDependencies(); // done by AlgoElement
	}

	/**
	 * @return resulting text
	 */
	public GeoText getGeoText() {
		return text;
	}

	// calc the current value of the arithmetic tree
	@Override
	public final void compute() {

		// whether to use a formula renderer
		boolean useLaTeX = true;
		// undefined 0/0 should be ?, undefined If[x>0,"a"] should be ""
		if (!geo.isDefined() && !geo.isGeoText()) {
			text.setTextString("?");
		}
		if ((substituteVars != null && !substituteVars.isDefined())
				|| showName != null && !showName.isDefined()) {
			text.setTextString("");

		} else {
			useLaTeX = computeValid();
		}

		text.setLaTeX(useLaTeX, false);
	}

	private boolean computeValid() {
		boolean show = showName != null && showName.getBoolean();
		boolean substitute = substituteVars == null || substituteVars.getBoolean();
		if (!geo.isLabelSet()) {
			// eg FormulaText[(1,1), true, true]
			show = false;
		}

		StringTemplate tpl = text.getStringTemplate().deriveReal().deriveWithSimplification();

		GeoElement geoToShow = geo;
		if (geo.getCorrespondingCasCell() != null) {
			// it's a twin geo, display the corresponding CAS cell
			geoToShow = geo.getCorrespondingCasCell();
		}
		if (show) {
			if (geoToShow.isGeoCasCell()) {
				// input: overriding rounding is probably OK
				text.setTextString(
						((GeoCasCell) geoToShow).getOutputOrInput(StringTemplate.numericLatex, substitute));

			} else {
				text.setTextString(geoToShow.getLaTeXAlgebraDescription(substitute, tpl));
			}
			if (text.getTextString() == null) {
				String desc = geoToShow.getAlgebraDescription(text.getStringTemplate());
				if (geoToShow.hasIndexLabel()) {
					desc = GeoElement.indicesToHTML(desc, true);
				}
				text.setTextString(desc);
				return false;
			}
		} else if (geoToShow.isGeoText()) {
			text.setTextString(((GeoText) geo).getTextString());
		} else {
			String textString = null;
			if (geoToShow.isGeoCasCell()) {
				GeoCasCell geoCasCell = (GeoCasCell) geoToShow;
				ExpressionValue geoCasCellValue = geoCasCell.getValue();
				if (geoCasCellValue != null) {
					textString = geoCasCellValue.toString(geoCasCell.getLaTeXTemplate());
				}
			}
			if (textString == null) {
				ExpressionNode definition = geoToShow.getDefinition();
				if (definition != null) {
					definition.initRationalizedFraction();
				}
				textString = getGeoString(geoToShow, tpl, substitute);
			}
			text.setTextString(textString);
		}
		return true;
	}

	@Override
	public boolean isLaTeXTextCommand() {
		return true;
	}
}
