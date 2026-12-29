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

import static org.geogebra.common.kernel.arithmetic.ExpressionNode.getLabelOrDefinition;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

import org.geogebra.common.kernel.CommandLookupStrategy;
import org.geogebra.common.kernel.Kernel;
import org.geogebra.common.kernel.Macro;
import org.geogebra.common.kernel.StringTemplate;
import org.geogebra.common.kernel.arithmetic.ExpressionNodeConstants.StringType;
import org.geogebra.common.kernel.arithmetic.variable.Variable;
import org.geogebra.common.kernel.commands.CommandNotLoadedError;
import org.geogebra.common.kernel.commands.Commands;
import org.geogebra.common.kernel.commands.EvalInfo;
import org.geogebra.common.kernel.geos.GeoCasCell;
import org.geogebra.common.kernel.geos.GeoDummyVariable;
import org.geogebra.common.kernel.geos.GeoElement;
import org.geogebra.common.kernel.geos.GeoFunction;
import org.geogebra.common.kernel.geos.GeoSymbolic;
import org.geogebra.common.kernel.kernelND.GeoElementND;
import org.geogebra.common.main.App;
import org.geogebra.common.main.Localization;
import org.geogebra.common.main.MyError;
import org.geogebra.common.plugin.Operation;
import org.geogebra.common.util.debug.Log;
import org.geogebra.editor.share.input.Character;
import org.geogebra.editor.share.util.TemplateCommands;
import org.geogebra.editor.share.util.Unicode;
import org.jspecify.annotations.NonNull;
import org.jspecify.annotations.Nullable;

import com.google.j2objc.annotations.Weak;

/**
 *
 * @author Markus
 */
public class Command extends ValidExpression implements ReplaceChildrenByValues, GetItem {

	private static final String DEFAULT_FUNCTION_VAR_NAME = "x";
	// list of arguments
	private final ArrayList<ExpressionNode> args = new ArrayList<>();
	private String name; // internal command name (in English)

	@Weak
	private final Kernel kernel;

	@Weak
	private final App app;

	private GeoElementND[] evalGeos; // evaluated Elements
	private Macro macro; // command may correspond to a macro
	private boolean allowEvaluationForTypeCheck;
	private StringBuilder sbToString;

	private ExpressionValueType lastType = null;
	private boolean respectingFilters = true;

	/**
	 * for commands with different output types and that need to know each
	 * length to set labels correctly
	 */
	private int[] outputSizes;

	/**
	 * Creates a new command object.
	 *
	 * @param kernel
	 *            kernel
	 * @param name
	 *            internal name or translated name
	 * @param translateName
	 *            true to translate name to internal
	 *
	 */
	public Command(Kernel kernel, String name, boolean translateName) {
		this(kernel, name, translateName, true);
	}

	/**
	 * Creates a new command object.
	 *
	 * @param kernel
	 *            kernel
	 * @param name
	 *            internal name or translated name
	 * @param translateName
	 *            true to translate name to internal
	 * @param allowEvaluationForTypeCheck
	 *            whether this command is allowed to be evaluated in type checks
	 *            like isTextValue()
	 */
	public Command(
			Kernel kernel, String name, boolean translateName, boolean allowEvaluationForTypeCheck) {
		this.kernel = kernel;
		app = kernel.getApplication();
		this.allowEvaluationForTypeCheck =
				app.getConfig().isCASEnabled() && allowEvaluationForTypeCheck;

		/*
		 * need to check app.isUsingInternalCommandNames() due to clash with
		 * BinomialDist=Binomial Binomial=BinomialCoefficient Should also allow
		 * other languages to use English names for different commands
		 */

		if (!translateName || kernel.getCommandLookupStrategy() == CommandLookupStrategy.XML) {
			this.name = name;
		} else if (kernel.getCommandLookupStrategy() == CommandLookupStrategy.SCRIPT) {
			String normalized = Commands.lookupInternal(name);
			this.name = normalized == null ? name : normalized;
		} else {
			// translate command name to internal name
			this.name = app.getReverseCommand(name);
			// in CAS functions get parsed as commands as well and we want to
			// keep the name
			if (this.name == null) {
				this.name = name;
			}
		}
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

	/**
	 * @param arg
	 *            argument to add
	 */
	public void addArgument(ExpressionNode arg) {
		args.add(arg);
	}

	/**
	 * Returns the name of the variable at the specified argument position. If
	 * there is no variable name at this position, null is returned.
	 *
	 * @param i
	 *            position
	 * @return name of the variable at the specified argument position
	 */
	public String getVariableName(int i) {
		if (i >= args.size()) {
			return null;
		}

		ExpressionValue ev = args.get(i).unwrap();
		if (ev instanceof Variable) {
			return ((Variable) ev).getName(StringTemplate.defaultTemplate);
		} else if (ev instanceof GeoElement) {
			// XML Handler looks up labels of GeoElements
			// so we may end up having a GeoElement object here
			// return its name to use as local variable name
			GeoElement geo = (GeoElement) ev;
			if (geo.isLabelSet() || geo.isLocalVariable()) {
				return ((GeoElement) ev).getLabelSimple();
			}

		} else if (ev instanceof FunctionVariable) {
			return ((FunctionVariable) ev).getSetVarString();
		} else if (ev instanceof Function) {
			String str = ev.toString(StringTemplate.defaultTemplate);
			if (str.length() == 1 && Character.isLetter(str.charAt(0))) {
				return str;
			}
		} else if (ExpressionNode.isImaginaryUnit(ev)) {
			return Unicode.IMAGINARY + "";
		} else if (ev instanceof MySpecialDouble) {
			if (((MySpecialDouble) ev).isEulerConstant()) {
				return Unicode.EULER_STRING;
			}
		} else if (ev instanceof ValidExpression) {
			Log.debug(((ValidExpression) ev).getLabel() + " valid expression label");
		}

		return null;
	}

	/**
	 * @return array of arguments
	 */
	public ExpressionNode[] getArguments() {
		return args.toArray(new ExpressionNode[0]);
	}

	/**
	 * @param i
	 *            index
	 * @return i-th argument
	 */
	public ExpressionNode getArgument(int i) {
		return args.get(i);
	}

	/**
	 * @param i
	 *            index
	 * @param en
	 *            argument
	 */
	public void setArgument(int i, ExpressionNode en) {
		args.set(i, en);
	}

	/**
	 * @return number of arguments
	 */
	public int getArgumentNumber() {
		return args.size();
	}

	/**
	 * @return internal command name
	 */
	public String getName() {
		return name;
	}

	@Override
	public String toString(StringTemplate tpl) {
		return toString(true, false, tpl);
	}

	@Override
	public String toValueString(StringTemplate tpl) {
		return toString(false, false, tpl);
	}

	@Override
	public String toLaTeXString(boolean symbolic, StringTemplate tpl) {
		return toString(symbolic, true, tpl);
	}

	/**
	 * @param commandName internal command name
	 * @param argumentCount number of arguments
	 * @return whether an exponent or factorial written after the command's LaTeX would look like
	 * part of it (e.g. ∫ x² dx² instead of (∫ x² dx)²)
	 */
	public static boolean needsBracketsForSuffix(@NonNull String commandName, int argumentCount) {
		return isIntegral(commandName) || isSumOrProductWithLimits(commandName, argumentCount);
	}

	private static boolean isIntegral(String commandName) {
		return "Integral".equals(commandName)
				|| "NIntegral".equals(commandName)
				|| "IntegralSymbolic".equals(commandName);
	}

	/**
	 * @param commandName internal command name
	 * @param argumentCount number of arguments
	 * @return whether the command's LaTeX is a sum or product symbol with limits, which has no
	 * closing delimiter (e.g. ∑ n + 1 instead of (∑ n) + 1)
	 */
	public static boolean isSumOrProductWithLimits(@NonNull String commandName, int argumentCount) {
		return ("Sum".equals(commandName) || "Product".equals(commandName)) && argumentCount == 4;
	}

	private String toString(boolean symbolic, boolean LaTeX, StringTemplate tpl) {
		switch (tpl.getStringType()) {
			case GIAC:
				return kernel.getGeoGebraCAS().getCASCommand(name, args, symbolic, tpl, SymbolicMode.NONE);
			case LATEX:
				if (sbToString == null) {
					sbToString = new StringBuilder();
				}
				sbToString.setLength(0);
				if (isIntegral(name)) {
					return getIntegralLaTeX(tpl);
				} else if (isSumOrProductWithLimits(name, getArgumentNumber())) {
					return getSumOrProductLaTeX(
							tpl,
							kernel.getLocalization(),
							"Sum".equals(name) ? "\\sum" : "\\prod",
							args.get(0),
							args.get(1),
							args.get(2),
							args.get(3));
				}
			default:
				if (tpl.isForEditorParser()) {
					// convert CellRange(A1,A3) to "A1:A3" when serializing for editor
					if ("CellRange".equals(name) && args.size() == 2) {
						return args.get(0).toString(tpl) + ":" + args.get(1).toString(tpl);
					}
				}

				if (sbToString == null) {
					sbToString = new StringBuilder();
				}
				sbToString.setLength(0);

				if (LaTeX || tpl.hasType(StringType.LATEX)) {
					sbToString.append(" \\left");
				}
				sbToString.append('(');
				int size = args.size();
				List<String> arguments = new ArrayList<>(size);
				for (int i = 0; i < size; i++) {
					int argumentStart = sbToString.length();
					sbToString.append(toString(args.get(i), symbolic, LaTeX, tpl));
					// Integral[f,0,1]
					// make sure that we add the parameter of the function too
					if ("Integral".equals(name)
							&& i == 0
							&& args.get(0).isExpressionNode()
							&& args.get(0).getLeft() instanceof GeoCasCell) {
						GeoCasCell casCell = (GeoCasCell) args.get(0).getLeft();
						if (casCell.isAssignmentVariableDefined() && args.get(0).getRight() == null) {
							sbToString.append("(").append(casCell.getFunctionVariable()).append(")");
						}
					}
					arguments.add(sbToString.substring(argumentStart));
					if (i < size - 1) {
						tpl.getCommaOptionalSpace(sbToString, kernel.getLocalization());
					}
				}
				if (LaTeX || tpl.hasType(StringType.LATEX)) {
					sbToString.append(" \\right");
				}
				sbToString.append(')');
				sbToString.insert(0, getCommandName(name, arguments, tpl, app.getLocalization()));

				return sbToString.toString();
		}
	}

	/*
	 * Guess the function variable from the first argument of Integral
	 * Side effect: replace f -> f(v) in the first argument
	 */
	private String getIntegralVar() {
		ExpressionNode argument = getArgument(0);
		SymbolicMode symbolicMode = kernel.getSymbolicMode();
		Set<GeoElement> vars = argument.getVariables(symbolicMode);
		String var = getFunctionVarName(argument, vars);
		for (GeoElement geo : vars) {
			// get function from construction
			String label = geo.getLabel(StringTemplate.defaultTemplate);
			GeoElement geoFunc = getKernel().getConstruction().geoTableVarLookup(label);
			GeoCasCell geoCASCell = getKernel().getConstruction().lookupCasCellLabel(label);
			replaceFunctionNode(geo, geoFunc);
			replaceFunctionNodeCas(geo, geoCASCell);
		}
		return var;
	}

	private String getFunctionVarName(ExpressionNode node, @NonNull Set<GeoElement> vars) {
		if (node.containsFreeFunctionVariable(DEFAULT_FUNCTION_VAR_NAME)) {
			return DEFAULT_FUNCTION_VAR_NAME;
		}
		// classic CAS: variables are GeoDummyVariable
		Set<String> dummyVarNames = getDummyVarNames(vars);
		// unbundled CAS: some variables are FunctionVariable
		for (ExpressionValue part : node) {
			if (part instanceof FunctionVariable) {
				dummyVarNames.add(((FunctionVariable) part).getSetVarString());
			}
		}
		// if we didn't find any free variable, look inside symbolics
		if (dummyVarNames.isEmpty()) {
			for (GeoElement el : vars) {
				if (el instanceof GeoSymbolic) {
					FunctionVariable[] functionVariables = ((GeoSymbolic) el).getFunctionVariables();
					for (FunctionVariable fv : functionVariables) {
						dummyVarNames.add(fv.getSetVarString());
					}
				}
			}
		}
		return dummyVarNames.stream()
				.min(Command::compareIntegralVar)
				.orElse(DEFAULT_FUNCTION_VAR_NAME);
	}

	private static int compareIntegralVar(String v1, String v2) {
		if (v1.equals(DEFAULT_FUNCTION_VAR_NAME)) {
			return v2.equals(DEFAULT_FUNCTION_VAR_NAME) ? 0 : -1;
		} else if (v2.equals(DEFAULT_FUNCTION_VAR_NAME)) {
			return 1;
		}
		return v1.compareTo(v2);
	}

	private static Set<String> getDummyVarNames(Set<GeoElement> vars) {
		final HashSet<String> list = new HashSet<>();
		for (GeoElement var : vars) {
			if (var instanceof GeoDummyVariable) {
				list.add(((GeoDummyVariable) var).getVarName());
			}
		}
		return list;
	}

	private void replaceFunctionNode(GeoElement geo, GeoElement geoFunc) {
		if (geo instanceof GeoDummyVariable && geoFunc != null && geoFunc.isGeoFunction()) {
			FunctionVariable functionVar = ((GeoFunction) geoFunc).getFunctionVariables()[0];
			replaceDummiesWithFunctionNode(functionVar, geoFunc, geoFunc.getLabelSimple());
		}
	}

	private void replaceDummiesWithFunctionNode(
			FunctionVariable functionVar, GeoElement fn, String labelSimple) {
		ExpressionNode funcNode = new ExpressionNode(kernel, fn, Operation.FUNCTION, functionVar);
		getArgument(0).traverse(Traversing.GeoDummyReplacer.getReplacer(labelSimple, funcNode, true));
	}

	private void replaceFunctionNodeCas(GeoElement geo, GeoCasCell geoCASCell) {
		if (geo instanceof GeoDummyVariable
				&& geoCASCell != null
				&& geoCASCell.getInputVE() instanceof Function) {
			FunctionVariable functionVar = geoCASCell.getFunctionVariables()[0];
			if (doesNotHaveAsArgument(functionVar)) {
				replaceDummiesWithFunctionNode(
						functionVar, geoCASCell, geoCASCell.getLabel(StringTemplate.defaultTemplate));
			}
		}
	}

	private boolean doesNotHaveAsArgument(FunctionVariable functionVar) {
		String funcStr = getArgument(0).toString(StringTemplate.defaultTemplate);
		return !funcStr.contains("(" + functionVar + ")");
	}

	private String getIntegralLaTeX(StringTemplate tpl) {
		String defaultVar = getIntegralVar();
		switch (getArgumentNumber()) {
			case 1:
				return getIntegralLaTeX(tpl, defaultVar, getArgument(0), null, null, null);
			case 2:
				return getIntegralLaTeX(tpl, defaultVar, getArgument(0), getArgument(1), null, null);
			case 3:
				return getIntegralLaTeX(
						tpl, defaultVar, getArgument(0), null, getArgument(1), getArgument(2));
			case 4:
				return getIntegralLaTeX(
						tpl, defaultVar, getArgument(0), getArgument(1), getArgument(2), getArgument(3));
			default:
				return getIntegralLaTeX(tpl, defaultVar, null, null, null, null);
		}
	}

	/**
	 * @param internalName internal command name
	 * @param arguments serialized arguments
	 * @param template output format
	 * @param localization translations of command names
	 * @return localized name or internal name if the command shows as a template in the editor
	 */
	public static @NonNull String getCommandName(
			@NonNull String internalName,
			@NonNull List<String> arguments,
			@NonNull StringTemplate template,
			@NonNull Localization localization) {
		boolean editorTemplate =
				template.isForEditorParser() && TemplateCommands.isTemplate(internalName, arguments);
		boolean localize = template.isPrintLocalizedCommandNames() && !editorTemplate;
		return localize ? localization.getCommand(internalName) : internalName;
	}

	/**
	 * @param template LaTeX template
	 * @param localization localization for the brackets
	 * @param symbol LaTeX symbol, \\sum or \\prod
	 * @param expression summand or factor
	 * @param variable index variable
	 * @param startValue start value of the index
	 * @param endValue end value of the index
	 * @return LaTeX of the sum or product with its limits
	 */
	public static @NonNull String getSumOrProductLaTeX(
			@NonNull StringTemplate template,
			@NonNull Localization localization,
			@NonNull String symbol,
			@NonNull ExpressionValue expression,
			@NonNull ExpressionValue variable,
			@NonNull ExpressionValue startValue,
			@NonNull ExpressionValue endValue) {
		ExpressionValue definition = expression;
		if (expression instanceof GeoElement geo && !geo.isLabelSet()) {
			definition = geo instanceof FunctionalNVar function
					? function.getFunctionExpression()
					: geo.getDefinition();
		}
		String body = getLabelOrDefinition(expression, template);
		if (definition instanceof ExpressionNode node
				&& !node.isLeaf()
				&& node.getOperation().compareTo(Operation.MULTIPLY) <= 0) {
			body = template.leftBracket(localization) + body + template.rightBracket(localization);
		}
		return symbol + "_{" + getLabelOrDefinition(variable, template) + "="
				+ getLabelOrDefinition(startValue, template) + "}^{"
				+ getLabelOrDefinition(endValue, template) + "}" + body;
	}

	/**
	 * Returns the LaTeX representation of an integral expression.
	 * @param template template
	 * @param defaultVariable fallback variable for dx (if variable is null)
	 * @param function function value
	 * @param startValue start limit
	 * @param endValue end limit
	 * @param variable integral variable
	 * @return LaTeX representation
	 */
	public static String getIntegralLaTeX(
			StringTemplate template,
			String defaultVariable,
			@Nullable ExpressionValue function,
			@Nullable ExpressionValue variable,
			@Nullable ExpressionValue startValue,
			@Nullable ExpressionValue endValue) {
		String result = "\\int";
		if (startValue != null && endValue != null) {
			String start = getLabelOrDefinition(startValue, template);
			String end = getLabelOrDefinition(endValue, template);
			result += "\\limits_{" + start + "}^{" + end + "}";
		} else {
			result += " ";
		}
		if (function != null) {
			result += getLabelOrDefinition(function, template);
		}
		result += "\\,\\mathrm{d}";
		result += variable != null ? getLabelOrDefinition(variable, template) : defaultVariable;
		return result;
	}

	private static String toString(
			ExpressionValue ev, boolean symbolic, boolean LaTeX, StringTemplate tpl) {
		if (LaTeX) {
			return ev.toLaTeXString(symbolic, tpl);
		}
		return symbolic ? ev.toString(tpl) : ev.toValueString(tpl);
	}

	/**
	 * @param info
	 *            context for evaluation
	 * @return array of resulting geos
	 */
	public GeoElementND[] evaluateMultiple(EvalInfo info) {
		return kernel.getAlgebraProcessor().processCommand(this, info);
	}

	@Override
	public ExpressionValue evaluate(StringTemplate tpl) {
		// not yet evaluated: process command
		if (evalGeos == null) {
			evalGeos = evaluateMultiple(new EvalInfo(false));
		}
		if (evalGeos != null && evalGeos.length >= 1) {
			return evalGeos[0];
		}
		Log.debug("invalid command evaluation: " + name);
		throw new MyError(
				app.getLocalization(), app.getLocalization().getInvalidInputError() + ":\n" + this);
	}

	/**
	 * Like evaluate, but does not necessarily produce GeoElement
	 *
	 * @param info
	 *            evaluation flags
	 * @return evaluation result
	 */
	public ExpressionValue simplify(EvalInfo info) {
		// not yet evaluated: process command
		ExpressionValue result =
				kernel.getAlgebraProcessor().simplifyCommand(this, info.withLabels(false));
		if (result instanceof GeoElement) {
			evalGeos = new GeoElement[] {(GeoElement) result};
		}
		if (result != null) {
			return result;
		}
		Log.debug("invalid command evaluation: " + name);
		throw new MyError(
				app.getLocalization(), MyError.Errors.InvalidInput, MyError.toErrorString(this));
	}

	@Override
	public void resolveVariables(EvalInfo info) {
		// standard case:
		// nothing to do here: argument variables are resolved
		// while command processing (see evaluate())

		// CAS parsing case: we need to resolve arguments also
		if (info.getSymbolicMode() != SymbolicMode.NONE) {
			for (ExpressionNode arg : args) {
				arg.resolveVariables(info);
			}

			// avoid evaluation of command
			allowEvaluationForTypeCheck = false;
		}
	}

	// rewritten to cope with {Root[f]}
	// Michael Borcherds 2008-10-02
	@Override
	public boolean isConstant() {

		// not yet evaluated: process command
		if (evalGeos == null) {
			if (!kernel.getAlgebraProcessor().getCommandDispatcher().hasProcessor(this)) {
				return false;
			}
			evalGeos = evaluateMultiple(new EvalInfo(false));
		}

		if (evalGeos == null || evalGeos.length == 0) {
			throw new MyError(
					app.getLocalization(), app.getLocalization().getInvalidInputError() + ":\n" + this);
		}

		for (GeoElementND evalGeo : evalGeos) {
			if (!evalGeo.isConstant()) {
				return false;
			}
		}
		return true;
	}

	@Override
	public boolean isLeaf() {
		// return evaluate().isLeaf();
		return true;
	}

	/*
	 * Type checking with evaluate Try to evaluate using GeoGebra if fails, try
	 * with CAS else throw Exception
	 */
	@Override
	public boolean isNumberValue() {
		return evaluatesToNumber(false);
	}

	@Override
	public ExpressionValueType getValueType() {
		if ("Sequence".equals(name)
				|| "IterationList".equals(name)
				|| "KeepIf".equals(name)
				|| "Identity".equals(name)) {
			return args.isEmpty() ? ValueType.UNKNOWN : ListValueType.of(args.get(0).getValueType());
		}
		if ("Function".equals(name)) {
			return ValueType.FUNCTION;
		}
		if ("Surface".equals(name) || ("Curve".equals(name) && args.size() > 5)) {
			return ValueType.PARAMETRIC3D;
		}
		if ("CurveCartesian".equals(name)) {
			return ValueType.PARAMETRIC2D;
		}
		if ("Vector".equals(name)
				&& !args.isEmpty()
				&& args.get(0).getValueType() == ValueType.VECTOR3D) {
			return ValueType.VECTOR3D;
		}
		if ("Vector".equals(name)) {
			return ValueType.NONCOMPLEX2D;
		}
		if (("Evaluate".equals(name)
						|| "Numerator".equals(name)
						|| "Denominator".equals(name)
						|| "Simplify".equals(name))
				&& !args.isEmpty()) {
			return args.get(0).getValueType();
		}
		Command evaluationCopy = this;
		if ("Sum".equals(name) && args.size() == 4) {
			return args.get(0).getValueType();
		}
		if ("Sum".equals(name) || "Product".equals(name)) {
			evaluationCopy = deepCopy(kernel);
		}
		if (lastType != null) {
			return lastType;
		}

		if (!allowEvaluationForTypeCheck) {
			return ValueType.UNKNOWN;
		}
		try {
			lastType = evaluationCopy.evaluate(StringTemplate.defaultTemplate).getValueType();
		} catch (Throwable ex) {
			if (!kernel.getGeoGebraCAS().isCommandAvailable(this)) {
				return lastType == null ? ValueType.UNKNOWN : lastType;
			}

			ExpressionValue ev =
					kernel.getGeoGebraCAS().getCurrentCAS().evaluateToExpression(this, null, kernel);
			if (ev != null) {
				lastType = ev.getValueType();
			} else {
				throw wrapError(ex);
			}
		}
		return lastType == null ? ValueType.UNKNOWN : lastType;
	}

	private MyError wrapError(Throwable ex) {
		return ex instanceof MyError
				? (MyError) ex
				: new MyError(kernel.getLocalization(), ex.getMessage());
	}

	@Override
	public boolean evaluatesToVectorNotPoint() {
		if (!allowEvaluationForTypeCheck) {
			return false;
		}
		try {
			return evaluate(StringTemplate.defaultTemplate) instanceof VectorValue;
		} catch (MyError | CommandNotLoadedError ex) {
			// if we run into command not loaded, it probably happened in Classic CAS because
			// algebra processor is evaluating commands bottom up
			ExpressionValue ev =
					kernel.getGeoGebraCAS().getCurrentCAS().evaluateToExpression(this, null, kernel);
			if (ev != null) {
				return ev.unwrap().evaluatesToNonComplex2DVector();
			}
			throw ex;
		}
	}

	@Override
	public boolean evaluatesToText() {
		return getValueType() == ValueType.TEXT;
	}

	@Override
	public Command deepCopy(Kernel kernel1) {
		Command c = new Command(kernel1, name, false);
		// copy arguments
		for (ExpressionNode arg : args) {
			c.addArgument(arg.getCopy(kernel1));
		}
		return c;
	}

	@Override
	public void replaceChildrenByValues(GeoElement geo) {
		for (ExpressionNode arg : args) {
			arg.replaceChildrenByValues(geo);
		}
	}

	@Override
	public void getVariables(Set<GeoElement> variables, SymbolicMode mode) {
		for (ExpressionNode arg : args) {
			arg.getVariables(variables, mode);
		}
	}

	@Override
	public final boolean contains(ExpressionValue ev) {
		return ev == this;
	}

	@Override
	public int getListDepth() {
		if ("x".equals(getName())
				|| "y".equals(getName())
				|| "z".equals(getName())
				|| "If".equals(getName())) {
			return this.getArgument(0).getListDepth();
		}
		// There we might add more commands that evaluate to matrix
		if ("Identity".equals(getName())) {
			return 2;
		}
		if (!allowEvaluationForTypeCheck) {
			return 0;
		}
		try {
			return evaluate(StringTemplate.defaultTemplate).getListDepth();
		} catch (MyError ex) {
			ExpressionValue ev =
					kernel.getGeoGebraCAS().getCurrentCAS().evaluateToExpression(this, null, kernel);
			if (ev != null) {
				return ev.unwrap().getListDepth();
			}
			throw ex;
		}
	}

	/**
	 * @return macro macro associated with this command
	 */
	public final Macro getMacro() {
		return macro;
	}

	/**
	 * @param macro
	 *            macro associated with this command
	 */
	public final void setMacro(Macro macro) {
		this.macro = macro;
	}

	@Override
	public boolean isTopLevelCommand() {
		return true;
	}

	@Override
	public boolean isTopLevelCommand(@NonNull String commandName) {
		return name.equals(commandName);
	}

	@Override
	public Command getTopLevelCommand() {
		return this;
	}

	@Override
	public String toOutputValueString(StringTemplate tpl) {
		return toValueString(tpl);
	}

	@Override
	public ExpressionValue traverse(Traversing t) {
		ExpressionValue v = t.process(this);
		if (v != this) {
			return v;
		}
		args.replaceAll(expressionNode -> expressionNode.traverse(t).wrap());
		return this;
	}

	@Override
	public int getChildCount() {
		return args.size();
	}

	@Override
	public ExpressionValue getChild(int index) {
		return args.get(index);
	}

	@Override
	public ExpressionValue getItem(int i) {
		return args.get(i);
	}

	@Override
	public boolean hasCoords() {
		return !("x".equals(name) || "y".equals(name) || "z".equals(name));
	}

	/**
	 * set output sizes
	 *
	 * @param sizes
	 *            output sizes
	 */
	public void setOutputSizes(int[] sizes) {
		outputSizes = sizes;
	}

	/**
	 *
	 * @return output sizes
	 */
	public int[] getOutputSizes() {
		return outputSizes;
	}

	@Override
	public int size() {
		return getArgumentNumber();
	}

	/**
	 * Replaces all Variable objects with the given varName in the arguments by
	 * the given FunctionVariable object.
	 *
	 * @param varName
	 *            variable name
	 * @param fVar
	 *            replacement variable
	 * @return number of replacements done
	 */
	public int replaceVariables(String varName, FunctionVariable fVar) {
		int replacements = 0;

		for (ExpressionNode arg : args) {
			replacements += arg.replaceVariables(varName, fVar);
		}

		return replacements;
	}

	@Override
	public ExpressionNode wrap() {
		return new ExpressionNode(kernel, this);
	}

	/**
	 * Helps pars x(expr) to either command, x-coord function or multiplication
	 * by x.
	 *
	 * @param en
	 *            parameter
	 * @param i
	 *            coordinate (0=x,1=y,2=z);
	 * @param mayCheck
	 *            whether we may compute the command to find output type
	 * @param undecided
	 *            array to which we can push the result if not clear whether
	 *            it's multiplication or function
	 * @param kernel
	 *            kernel
	 * @return parsed expression
	 */
	public static ExpressionNode xyzCAS(
			ValidExpression en,
			int i,
			boolean mayCheck,
			ArrayList<ExpressionNode> undecided,
			Kernel kernel) {
		Operation[] ops = new Operation[] {Operation.XCOORD, Operation.YCOORD, Operation.ZCOORD};

		ExpressionNode en2;
		if (en.evaluatesToList()) {
			Command cmd = new Command(kernel, "Element", true, mayCheck);
			cmd.addArgument(en.wrap());
			// Element uses 1 for first element
			cmd.addArgument(new MyDouble(kernel, i + 1).wrap());
			en2 = cmd.wrap();
		} else if (en.hasCoords()) {
			en2 = new ExpressionNode(kernel, en.unwrap(), ops[i], null);
			/*
			 * char funName = (char) ('x'+i); Command cmd = new Command(k,
			 * funName+"", true, mayCheck ); cmd.addArgument( en ); en2 =
			 * cmd.wrap();
			 */
		} else {
			char funName = (char) ('x' + i);
			en2 = new ExpressionNode(
					kernel, new FunctionVariable(kernel, funName + ""), Operation.MULTIPLY_OR_FUNCTION, en);
			undecided.add(en2);
		}
		return en2;
	}

	/**
	 * Change command name, useful eg for processing Rotate as RotateText
	 *
	 * @param string
	 *            new name for this command
	 */
	public void setName(String string) {
		this.name = string;
	}

	/**
	 * @return whether this command has a name of GeoGebra supported command
	 */
	public boolean isAvailable() {
		Commands c = null;
		try {
			c = Commands.valueOf(name);
		} catch (Exception expected) {
			// not found
		}
		return c != null;
	}

	public void setAllowEvaluationForTypeCheck(boolean allowEvaluationForTypeCheck) {
		this.allowEvaluationForTypeCheck = allowEvaluationForTypeCheck;
	}

	/**
	 * Remove last argument and return it.
	 * @return last argument
	 */
	public ExpressionNode removeLastArgument() {
		return args.remove(args.size() - 1);
	}

	/**
	 * @param respectingFilters whether command is subject to command filtering
	 */
	public void setRespectingFilters(boolean respectingFilters) {
		this.respectingFilters = respectingFilters;
	}

	/**
	 * @return whether command is subject to command filtering
	 */
	public boolean isRespectingFilters() {
		return respectingFilters;
	}
}
