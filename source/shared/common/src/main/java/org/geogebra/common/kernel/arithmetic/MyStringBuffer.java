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

package org.geogebra.common.kernel.arithmetic;

import java.util.Set;

import org.geogebra.common.kernel.Kernel;
import org.geogebra.common.kernel.StringTemplate;
import org.geogebra.common.kernel.commands.EvalInfo;
import org.geogebra.common.kernel.geos.GeoElement;
import org.geogebra.common.main.Localization;

import com.google.j2objc.annotations.Weak;

/**
 * Helper class to evaluate expressions with GeoText objects in it.
 *
 * @see ExpressionNode#evaluate(StringTemplate)
 * @author Markus Hohenwarter
 */
public class MyStringBuffer extends ValidExpression implements TextValue {

	private final StringBuilder sb;

	@Weak
	private final Kernel kernel;

	/**
	 * @param kernel
	 *            Kernel
	 * @param str
	 *            text
	 */
	public MyStringBuffer(Kernel kernel, String str) {
		sb = new StringBuilder(str);
		this.kernel = kernel;
	}

	/**
	 * @param str
	 *            text to append
	 */
	public void append(String str) {
		sb.append(str);
	}

	/**
	 * @param pos
	 *            position to insert (same as in String#insert)
	 * @param str
	 *            text to insert
	 */
	public void insert(int pos, String str) {
		sb.insert(pos, str);
	}

	@Override
	public String toString(StringTemplate tpl) {
		StringBuilder temp = new StringBuilder();

		temp.append("\"");
		temp.append(sb);
		temp.append("\"");

		return temp.toString();
	}

	@Override
	public void resolveVariables(EvalInfo info) {
		// MyStringBuffer never has variables
	}

	@Override
	public boolean isConstant() {
		return true;
	}

	@Override
	public boolean isLeaf() {
		return true;
	}

	@Override
	public boolean isNumberValue() {
		return false;
	}

	@Override
	public boolean evaluatesToText() {
		return true;
	}

	@Override
	public MyStringBuffer deepCopy(Kernel kernelForCopy) {
		return getText();
	}

	@Override
	public void getVariables(Set<GeoElement> variables, SymbolicMode symbolicMode) {
		// constant
	}

	@Override
	public final String toValueString(StringTemplate tpl) {
		return sb.toString();
	}

	@Override
	public final String toOutputValueString(StringTemplate tpl) {
		StringBuffer sb2 = new StringBuffer(sb.length() + 2);

		sb2.append('"');
		sb2.append(sb);
		sb2.append('"');

		return sb2.toString();
	}

	@Override
	public final String toLaTeXString(boolean symbolic, StringTemplate tpl) {
		return sb.toString();
	}

	@Override
	public MyStringBuffer getText() {
		return new MyStringBuffer(kernel, sb.toString());
	}

	@Override
	public final boolean contains(ExpressionValue ev) {
		return ev == this;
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
	public ExpressionNode wrap() {
		return new ExpressionNode(kernel, this);
	}

	@Override
	public ValueType getValueType() {
		return ValueType.TEXT;
	}

	@Override
	public String getTextString() {
		return sb.toString();
	}
}
