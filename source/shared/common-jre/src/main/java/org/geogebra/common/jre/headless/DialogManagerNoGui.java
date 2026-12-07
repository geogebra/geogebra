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

package org.geogebra.common.jre.headless;

import java.util.ArrayList;

import org.geogebra.common.awt.GPoint;
import org.geogebra.common.euclidian.EuclidianController;
import org.geogebra.common.euclidian.EuclidianView;
import org.geogebra.common.gui.dialog.TextInputDialog;
import org.geogebra.common.gui.dialog.handler.NumberInputHandler;
import org.geogebra.common.gui.dialog.handler.SegmentHandler;
import org.geogebra.common.kernel.geos.GeoBoolean;
import org.geogebra.common.kernel.geos.GeoElement;
import org.geogebra.common.kernel.geos.GeoFunction;
import org.geogebra.common.kernel.geos.GeoNumberValue;
import org.geogebra.common.kernel.geos.GeoPolygon;
import org.geogebra.common.kernel.geos.GeoText;
import org.geogebra.common.kernel.kernelND.GeoCoordSys2D;
import org.geogebra.common.kernel.kernelND.GeoPointND;
import org.geogebra.common.kernel.kernelND.GeoSegmentND;
import org.geogebra.common.main.App;
import org.geogebra.common.main.DialogManager;
import org.geogebra.common.main.OptionType;
import org.geogebra.common.main.error.ErrorHandler;
import org.geogebra.common.main.error.ErrorHelper;
import org.geogebra.common.util.AsyncOperation;

/**
 * Dialog manager for tests.
 *
 * @author Zbynek
 */
public class DialogManagerNoGui extends DialogManager implements ErrorHandler {

	private final String[] inputs;
	private int position = 0;

	/**
	 * @param app
	 *            app
	 * @param inputs
	 *            prefilled inputs
	 */
	public DialogManagerNoGui(App app, String[] inputs) {
		super(app);
		this.inputs = inputs;
	}

	@Override
	public boolean showFunctionInspector(GeoFunction geoFunction) {
		// TODO Auto-generated method stub
		return false;
	}

	@Override
	public void showDataSourceDialog(int mode, boolean doAutoLoadSelectedGeos) {
		// TODO Auto-generated method stub
	}

	@Override
	public void showNumberInputDialogSegmentFixed(String title, final GeoPointND startPoint) {
		final NumberInputHandler handler =
				new NumberInputHandler(startPoint.getKernel().getAlgebraProcessor());
		new SegmentHandler(startPoint, startPoint.getKernel())
				.doSegmentFixedAsync(getInput(), handler, this, obj -> {
					// ignore
				});
	}

	@Override
	public void showNumberInputDialogAngleFixed(
			String menu,
			GeoSegmentND[] selectedSegments,
			GeoPointND[] selectedPoints,
			GeoElement[] selGeos,
			EuclidianController ec) {
		DialogManager.createAngleFixed(
				selectedPoints[0].getKernel(),
				getInput(),
				getClockwise(),
				this,
				selectedSegments,
				selectedPoints,
				obj -> {
					// ignore
				},
				ec);
	}

	private boolean getClockwise() {
		return true;
	}

	@Override
	public boolean showSliderCreationDialog(int x, int y) {
		// TODO Auto-generated method stub
		return false;
	}

	@Override
	public void showNumberInputDialogRotate(
			String title,
			GeoPolygon[] selectedPolygons,
			GeoPointND[] selectedPoints,
			GeoElement[] selGeos,
			EuclidianController ec) {
		DialogManager.rotateObject(
				app,
				getInput(),
				getClockwise(),
				selectedPolygons,
				new DialogManager.CreateGeoForRotatePoint(selectedPoints[0]),
				selGeos,
				ec,
				this,
				obj -> {
					// ignore
				});
	}

	@Override
	public void showNumberInputDialogDilate(
			String title,
			GeoPolygon[] selectedPolygons,
			GeoPointND[] selectedPoints,
			GeoElement[] selGeos,
			EuclidianController ec) {
		// TODO Auto-generated method stub
	}

	@Override
	public void showNumberInputDialogRegularPolygon(
			String menu,
			EuclidianController ec,
			GeoPointND geoPoint1,
			GeoPointND geoPoint2,
			GeoCoordSys2D direction) {
		DialogManager.makeRegularPolygon(
				app, ec, getInput(), geoPoint1, geoPoint2, direction, this, ok -> {
					// ignore
				});
	}

	@Override
	public void showBooleanCheckboxCreationDialog(GPoint corner, GeoBoolean bool) {
		// TODO Auto-generated method stub

	}

	@Override
	public void showNumberInputDialogCirclePointRadius(
			String title, GeoPointND geoPointND, EuclidianView view) {
		String input = getInput();
		if (input == null) {
			return;
		}
		NumberInputHandler handler = new NumberInputHandler(app.getKernel().getAlgebraProcessor());
		handler.processInput(input, ErrorHelper.silent(), success -> {
			if (success) {
				app.getKernel().getAlgoDispatcher().circle(null, geoPointND, handler.getNum());
			}
		});
	}

	@Override
	public void showNumberInputDialog(
			String title, String message, String initText, AsyncOperation<GeoNumberValue> callback) {
		// TODO Auto-generated method stub
	}

	@Override
	public void showNumberInputDialog(
			String title,
			String message,
			String initText,
			boolean changingSign,
			String checkBoxText,
			AsyncOperation<GeoNumberValue> callback) {
		// TODO Auto-generated method stub
	}

	@Override
	public void showAngleInputDialog(
			String title, String message, String initText, AsyncOperation<GeoNumberValue> callback) {
		// TODO Auto-generated method stub
	}

	@Override
	public boolean showButtonCreationDialog(int x, int y, boolean textfield) {
		// TODO Auto-generated method stub
		return false;
	}

	@Override
	public void closeAll() {
		// TODO Auto-generated method stub
	}

	@Override
	public void showRenameDialog(GeoElement geo, boolean b, String label, boolean c) {
		// TODO Auto-generated method stub
	}

	@Override
	public void showPropertiesDialog(ArrayList<GeoElement> geos) {
		// TODO Auto-generated method stub
	}

	@Override
	public void showPropertiesDialog(OptionType type, ArrayList<GeoElement> geos) {
		// TODO Auto-generated method stub

	}

	@Override
	public TextInputDialog createTextDialog(GeoText text, GeoPointND startPoint, boolean rw) {
		return null;
	}

	@Override
	public void showError(String msg) {
		throw new RuntimeException(msg);
	}

	@Override
	public void showCommandError(String command, String message) {
		// TODO Auto-generated method stub
	}

	@Override
	public String getCurrentCommand() {
		return null;
	}

	@Override
	public boolean onUndefinedVariables(String string, AsyncOperation<String[]> callback) {
		// TODO Auto-generated method stub
		return false;
	}

	@Override
	public void resetError() {
		// TODO Auto-generated method stub
	}

	/**
	 * @return next prefilled input
	 */
	private String getInput() {
		return inputs[position++];
	}
}
