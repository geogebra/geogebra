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
import org.geogebra.common.kernel.Kernel;
import org.geogebra.common.kernel.StringTemplate;
import org.geogebra.common.kernel.arithmetic.Command;
import org.geogebra.common.kernel.arithmetic.VectorNDValue;
import org.geogebra.common.kernel.commands.Commands;
import org.geogebra.common.kernel.geos.CasEvaluableFunction;
import org.geogebra.common.kernel.geos.GeoElement;
import org.geogebra.common.kernel.geos.GeoNumeric;
import org.geogebra.common.main.PreviewFeature;
import org.geogebra.common.plugin.Operation;

/**
 * Sum or product of an expression evaluated for every integer value of a variable between a start
 * and an end value, i.e. {@code Sum/Product(<Expression>, <Variable>, <Start Value>, <End Value>)}.
 */
public class AlgoFoldExpression extends AlgoElement {

	private GeoElement expression; // input
	private GeoNumeric to; // input
	private GeoElement resultFun;
	private Operation op;
	private FoldComputer foldComputer;
	private GeoNumeric from;
	private GeoNumeric var;

	/**
	 * Creates a labeled sum or product of an expression over a range of variable values.
	 *
	 * @param cons
	 *            construction
	 * @param label
	 *            output label
	 * @param expression
	 *            expression evaluated for each value of the variable
	 * @param var
	 *            variable
	 * @param from
	 *            start value of the variable
	 * @param to
	 *            end value of the variable
	 * @param op
	 *            operation used to combine the values ({@code PLUS} or {@code MULTIPLY})
	 */
	public AlgoFoldExpression(
			Construction cons,
			String label,
			GeoElement expression,
			GeoNumeric var,
			GeoNumeric from,
			GeoNumeric to,
			Operation op) {
		super(cons);
		this.expression = expression;
		this.var = var;
		this.from = from;
		this.to = to;
		this.op = op;
		this.foldComputer = getComputer(expression);
		resultFun = foldComputer.getTemplate(cons, expression.getGeoClassType());
		if (op == Operation.MULTIPLY && resultFun instanceof VectorNDValue) {
			((VectorNDValue) resultFun).setMode(Kernel.COORD_COMPLEX);
		}
		setInputOutput();
		compute();
		resultFun.setLabel(label);
	}

	private static FoldComputer getComputer(GeoElement expression) {
		switch (expression.getGeoClassType()) {
			case POINT:
			case POINT3D:
			case VECTOR:
			case VECTOR3D:
				return new PointNDFold();
			case FUNCTION_NVAR:
				return new FunctionNvarFold();
			case FUNCTION:
				return new FunctionFold();
			case LIST:
				return new ListFold();
			case TEXT:
				return new TextFold();
		}
		return new NumberFold();
	}

	@Override
	protected void setInputOutput() {
		input = new GeoElement[4];
		input[0] = expression;
		input[1] = var;
		input[2] = from;
		input[3] = to;

		setOnlyOutput(resultFun);
		setDependencies(); // done by AlgoElement
	}

	/**
	 * Returns result
	 *
	 * @return sum of functions
	 */
	public GeoElement getResult() {
		return resultFun;
	}

	@Override
	public final void compute() {
		// Sum[{x^2,x^3}]
		var.setValue(from.getDouble());
		updateLocalVar();
		GeoElement fn = expression.copyInternal(cons);
		if (fn instanceof CasEvaluableFunction) {
			((CasEvaluableFunction) fn).replaceChildrenByValues(var);
		}
		if (!from.isFinite() || !to.isFinite()) {
			resultFun.setUndefined();
			return;
		}

		foldComputer.setFrom(fn, kernel);
		for (int i = (int) from.getDouble() + 1; i <= to.getDouble(); i++) {
			var.setValue(i);
			updateLocalVar();
			fn = expression.copyInternal(cons);
			if (fn instanceof CasEvaluableFunction) {
				((CasEvaluableFunction) fn).replaceChildrenByValues(var);
			}
			foldComputer.add(fn, op);
		}
		foldComputer.finish();
	}

	private void updateLocalVar() {
		// set local variable to given value
		AlgoElement expressionParentAlgo = expression.getParentAlgorithm();
		// update var's algorithms until we reach expression
		if (expressionParentAlgo != null) {
			// update all dependent algorithms of the local variable var

			var.getAlgoUpdateSet().updateAllUntil(expressionParentAlgo);

			this.setStopUpdateCascade(false);
			expressionParentAlgo.update();
		}
	}

	@Override
	public String getDefinition(StringTemplate tpl) {
		if (!tpl.isLatex() || !usesLaTeXTemplate()) {
			return super.getDefinition(tpl);
		}
		String symbol = op == Operation.PLUS ? "\\sum" : "\\prod";
		return Command.getSumOrProductLaTeX(tpl, getLoc(), symbol, expression, var, from, to);
	}

	@Override
	public boolean usesLaTeXTemplate() {
		return PreviewFeature.isAvailable(PreviewFeature.MATH_TEMPLATES);
	}

	@Override
	public Commands getClassName() {
		return op == Operation.PLUS ? Commands.Sum : Commands.Product;
	}
}
