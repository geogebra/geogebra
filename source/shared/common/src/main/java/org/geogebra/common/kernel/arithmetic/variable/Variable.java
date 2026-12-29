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

package org.geogebra.common.kernel.arithmetic.variable;

import java.util.List;
import java.util.Set;

import org.geogebra.common.kernel.Kernel;
import org.geogebra.common.kernel.StringTemplate;
import org.geogebra.common.kernel.arithmetic.ExpressionNode;
import org.geogebra.common.kernel.arithmetic.ExpressionValue;
import org.geogebra.common.kernel.arithmetic.ExpressionValueType;
import org.geogebra.common.kernel.arithmetic.FunctionVariable;
import org.geogebra.common.kernel.arithmetic.SymbolicMode;
import org.geogebra.common.kernel.arithmetic.ValidExpression;
import org.geogebra.common.kernel.arithmetic.ValueType;
import org.geogebra.common.kernel.commands.EvalInfo;
import org.geogebra.common.kernel.geos.GeoCasCell;
import org.geogebra.common.kernel.geos.GeoDummyVariable;
import org.geogebra.common.kernel.geos.GeoElement;
import org.geogebra.common.kernel.geos.GeoElementSpreadsheet;
import org.geogebra.common.main.Localization;
import org.geogebra.common.main.MyError.Errors;
import org.geogebra.common.main.MyParseError;
import org.geogebra.common.plugin.Operation;
import org.geogebra.common.util.StringUtil;

import com.google.j2objc.annotations.Weak;

/**
 *
 * @author Markus Hohenwarter
 *
 */
public class Variable extends ValidExpression {

	private String name;

	@Weak
	private final Kernel kernel;

	private final VariableReplacerAlgorithm variableReplacerAlgorithm;

	/**
	 * Creates new VarString
	 *
	 * @param kernel
	 *            kernel
	 * @param name
	 *            variable name
	 **/
	public Variable(Kernel kernel, String name) {
		this.name = name;
		this.kernel = kernel;
		variableReplacerAlgorithm = new VariableReplacerAlgorithm(kernel);
	}

	@Override
	public Variable deepCopy(Kernel kernel1) {
		return new Variable(kernel1, name);
	}

	/**
	 * @param tpl
	 *            string template
	 * @return variable name
	 */
	public String getName(StringTemplate tpl) {
		return toString(tpl);
	}

	@Override
	public boolean isConstant() {
		return false;
	}

	@Override
	public boolean isLeaf() {
		return true;
	}

	/**
	 * Looks up the name of this variable in the kernel and returns the
	 * according GeoElement object.
	 *
	 * @param allowAutoCreateGeoElement
	 *            true to allow creating new objects
	 * @param throwError
	 *            when true, error is thrown when geo not found. Otherwise null
	 *            is returned in such case.
	 * @param allowMultiLetterVariables
	 *            when false, allow only single letter variables
	 *            or followed by apostrophes or subscript (only for inputbox)
	 * @param mode
	 *            symbolic mode
	 * @return GeoElement with same label
	 */
	public GeoElement resolve(
			boolean allowAutoCreateGeoElement,
			boolean throwError,
			SymbolicMode mode,
			boolean allowMultiLetterVariables) {
		if (mode == SymbolicMode.SYMBOLIC) {
			return new GeoDummyVariable(kernel.getConstruction(), name);
		}
		GeoElement resolvedElement = lookupLabel(allowAutoCreateGeoElement, mode);
		boolean resolveVariable = allowMultiLetterVariables || acceptLabelInputbox();
		if ((resolvedElement != null && resolveVariable) || (resolvedElement == null && !throwError)) {
			return resolvedElement;
		}
		if (mode == SymbolicMode.SYMBOLIC_AV) {
			return new GeoDummyVariable(kernel.getConstruction(), name);
		}
		Localization localization = kernel.getApplication().getLocalization();
		throw new MyParseError(localization, Errors.UndefinedVariable, name);
	}

	private GeoElement lookupLabel(boolean allowAutoCreateGeoElement, SymbolicMode symbolicMode) {
		return kernel.lookupLabel(name, allowAutoCreateGeoElement, symbolicMode);
	}

	private boolean acceptLabelInputbox() {
		// single letter
		if (name.length() == 1) {
			return true;
		}
		// single letter followed by subscript
		if (name.charAt(1) == '_' && name.charAt(2) == '{' && name.charAt(name.length() - 1) == '}') {
			return true;
		}
		// single letter followed by apostrophes
		String noApostrophes = name.replaceAll("'", "");
		return noApostrophes.length() == 1;
	}

	/**
	 * Looks up the name of this variable in the kernel and returns the
	 * according GeoElement object. For absolute spreadsheet reference names
	 * like A$1 or $A$1 a special ExpressionNode wrapper object is returned that
	 * preserves this special name for displaying of the expression.
	 *
	 * @param mode
	 *            symbolic mode
	 * @param multipleUnassignedAllowed
	 *            whether to allow splitting into multiple unassigned variables
	 * @param allowMultiLetterVariables
	 *         whether multiple letter variable name are allowed
	 * @return GeoElement whose label is name of this variable or ExpressionNode
	 *         wrapping spreadsheet reference
	 */
	public final ExpressionValue resolveAsExpressionValue(
			SymbolicMode mode, boolean multipleUnassignedAllowed, boolean allowMultiLetterVariables) {
		boolean allowAutoCreateGeoElement = (mode == SymbolicMode.NONE) && !multipleUnassignedAllowed;
		return resolveAsExpressionValue(
				mode,
				multipleUnassignedAllowed,
				allowMultiLetterVariables,
				allowAutoCreateGeoElement,
				false);
	}

	/**
	 * Looks up the name of this variable in the kernel and returns the
	 * according GeoElement object. For absolute spreadsheet reference names
	 * like A$1 or $A$1 a special ExpressionNode wrapper object is returned that
	 * preserves this special name for displaying of the expression.
	 * @param info contains flags defining how to handle automatic creation of objects
	 * @return element with matching label or expression
	 */
	public final ExpressionValue resolveAsExpressionValue(EvalInfo info) {
		boolean autoCreateObjects =
				info.isAutoCreateObjects() && (info.getSymbolicMode() == SymbolicMode.NONE);
		return resolveAsExpressionValue(
				info.getSymbolicMode(),
				info.isMultipleUnassignedAllowed(),
				info.isMultiLetterVariablesAllowed(),
				autoCreateObjects,
				info.isForSpreadsheet());
	}

	private ExpressionValue resolveAsExpressionValue(
			SymbolicMode mode,
			boolean multipleUnassignedAllowed,
			boolean allowMultiLetterVariables,
			boolean autoCreateObjects,
			boolean forSpreadsheet) {
		variableReplacerAlgorithm.setMultipleUnassignedAllowed(multipleUnassignedAllowed);

		GeoElement geo = resolve(autoCreateObjects, false, mode, allowMultiLetterVariables);
		if (geo == null) {
			if (kernel.getConstruction().isRegisteredFunctionVariable(name)) {
				return new FunctionVariable(kernel, name);
			}

			List<String> variants = StringUtil.labelVariants(name);
			if (variants != null) {
				for (String variant : variants) {
					if (kernel.getConstruction().isRegisteredFunctionVariable(variant)) {
						return new FunctionVariable(kernel, variant);
					}
				}
			}

			ExpressionValue replacement = replacement(name);
			if (!(replacement instanceof Variable)) {
				return replacement;
			}
			if (mode == SymbolicMode.SYMBOLIC_AV) {
				return resolveUnknownForCAS(forSpreadsheet);
			}
			return resolve(autoCreateObjects, true, mode, allowMultiLetterVariables);
		}

		// spreadsheet dollar sign reference
		// need to avoid CAS cell references, eg $1 (see #3206)
		if (name.indexOf('$') > -1
				&& !(geo instanceof GeoCasCell)
				&& !(geo instanceof GeoDummyVariable)) {
			// row and/or column dollar sign present?
			boolean colDollar = name.indexOf('$') == 0;
			boolean rowDollar = name.length() > 2 && name.indexOf('$', 1) > -1;
			Operation operation;
			if (rowDollar && colDollar) {
				operation = Operation.DOLLAR_VAR_ROW_COL;
			} else if (rowDollar) {
				operation = Operation.DOLLAR_VAR_ROW;
			} else {
				// if (col$)
				operation = Operation.DOLLAR_VAR_COL;
			}

			// build an expression node that wraps the resolved geo
			return new ExpressionNode(kernel, geo, operation, null);
		}

		// standard case: no dollar sign
		return geo;
	}

	private ExpressionValue resolveUnknownForCAS(boolean spreadsheet) {
		if (spreadsheet && GeoElementSpreadsheet.isSpreadsheetLabel(name)) {
			return kernel.getConstruction().createSpreadsheetGeoElement(null, name);
		}
		return new GeoDummyVariable(kernel.getConstruction(), name);
	}

	/**
	 * @param name
	 *            variable name
	 * @return interpretation, eg axxx -&gt; a*x*x
	 */
	public ExpressionValue replacement(String name) {
		return variableReplacerAlgorithm.replace(name);
	}

	@Override
	public void getVariables(Set<GeoElement> variables, SymbolicMode mode) {
		variables.add(resolve(mode == SymbolicMode.NONE, true, mode, true));
	}

	@Override
	public void resolveVariables(EvalInfo info) {
		// this has to be handled in ExpressionNode
	}

	@Override
	public String toString(StringTemplate tpl) {
		return tpl.printVariableName(name);
	}

	@Override
	public String toValueString(StringTemplate tpl) {
		return toString(tpl);
	}

	@Override
	public final String toLaTeXString(boolean symbolic, StringTemplate tpl) {
		return toString(tpl);
	}

	@Override
	public boolean isNumberValue() {
		return false;
	}

	@Override
	public final boolean isVariable() {
		return true;
	}

	@Override
	public final boolean contains(ExpressionValue ev) {
		return ev == this;
	}

	@Override
	public String toOutputValueString(StringTemplate tpl) {
		return toValueString(tpl);
	}

	/**
	 * @return kernel
	 */
	public Kernel getKernel() {
		return kernel;
	}

	@Override
	public Localization getLocalization() {
		return kernel.getLocalization();
	}

	@Override
	public boolean hasCoords() {
		GeoElement ge = kernel.lookupLabel(name, false, SymbolicMode.NONE);
		if (ge != null && !(ge instanceof GeoDummyVariable)) {
			return ge.hasCoords();
		}

		return false;
	}

	/**
	 * force the name to s, used by RelativeCopy
	 *
	 * @param s
	 *            new name
	 */
	public void setName(String s) {
		name = s;
	}

	/**
	 * @return variable name
	 */
	public String getName() {
		return name;
	}

	@Override
	public ExpressionNode wrap() {
		return new ExpressionNode(kernel, this);
	}

	@Override
	public ExpressionValueType getValueType() {
		GeoElement reference = kernel.lookupLabel(name);
		if (reference != null) {
			return reference.getValueType();
		}
		return "O".equals(name) ? ValueType.NONCOMPLEX2D : ValueType.UNKNOWN;
	}
}
