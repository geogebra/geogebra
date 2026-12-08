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

package org.geogebra.common.kernel.scripting;

import org.geogebra.common.gui.EdgeInsets;
import org.geogebra.common.kernel.Kernel;
import org.geogebra.common.kernel.arithmetic.Command;
import org.geogebra.common.kernel.commands.CommandProcessor;
import org.geogebra.common.kernel.commands.EvalInfo;
import org.geogebra.common.kernel.geos.GeoButton;
import org.geogebra.common.kernel.geos.GeoElement;
import org.geogebra.common.kernel.geos.GeoText;
import org.geogebra.common.main.MyError;
import org.geogebra.common.plugin.GeoClass;

/**
 * Button[],Button[caption]
 *
 * @author Zbynek
 *
 */
public class CmdButton extends CommandProcessor {

	private static final int OFFSET_X = 12;
	private static final int OFFSET_Y = 56;
	private static final int STACK_OFFSET_Y = 48;

	/**
	 * Create new command processor
	 *
	 * @param kernel
	 *            kernel
	 */
	public CmdButton(Kernel kernel) {
		super(kernel);
	}

	@Override
	public final GeoElement[] process(Command c, EvalInfo info) throws MyError {
		int n = c.getArgumentNumber();
		GeoElement[] arg;

		switch (n) {
			case 1:
				arg = resArgs(c, info);
				if (arg[0].isGeoText()) {
					GeoButton gb = createButton();
					gb.setCaption(((GeoText) arg[0]).getTextString());
					gb.setLabel(c.getLabel());
					return new GeoElement[] {gb};
				}
				throw argErr(c, arg[0]);
			case 0:
				GeoButton gb = createButton();
				gb.setLabel(c.getLabel());
				return new GeoElement[] {gb};

			default:
				throw argNumErr(c);
		}
	}

	private GeoButton createButton() {
		int count = cons.getGeoSetLabelOrder(GeoClass.BUTTON).size();
		EdgeInsets insets = kernel.getApplication().getActiveEuclidianView().getSafeAreaInsets();
		GeoButton button = GeoButton.getNewButton(cons);
		button.setLabelVisible(true);
		button.setAbsoluteScreenLoc(
				insets.getLeft() + OFFSET_X, insets.getTop() + OFFSET_Y + STACK_OFFSET_Y * count);
		return button;
	}
}
