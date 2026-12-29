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

package org.geogebra.common.main.localization;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.stream.Stream;

import org.geogebra.common.GeoGebraConstants;
import org.geogebra.common.kernel.Macro;
import org.geogebra.common.kernel.arithmetic.filter.OperationFilter;
import org.geogebra.common.kernel.commands.AlgebraProcessor;
import org.geogebra.common.kernel.commands.Commands;
import org.geogebra.common.kernel.parser.function.ParserFunctions;
import org.geogebra.common.main.App;
import org.geogebra.common.main.Localization;
import org.geogebra.common.main.syntax.EnglishCommandSyntax;
import org.geogebra.common.main.syntax.LocalizedCommandSyntax;
import org.geogebra.common.main.syntax.suggestionfilter.SyntaxFilter;
import org.geogebra.common.ownership.NonOwning;
import org.geogebra.common.util.LowerCaseDictionary;
import org.geogebra.common.util.ManualPage;
import org.geogebra.common.util.MatchedString;
import org.geogebra.common.util.debug.Log;
import org.jspecify.annotations.NonNull;
import org.jspecify.annotations.Nullable;

import com.google.j2objc.annotations.Weak;

public class AutocompleteProvider {
	@NonOwning
	@Weak
	private final @NonNull App app;

	private final boolean isForClassicCAS;
	private LocalizedCommandSyntax englishCommandSyntax;
	private @Nullable OperationFilter operationFilter;
	private static final Map<String, String> functionAliasSyntaxes =
			Map.of(Commands.nCr.name(), ParserFunctions.COMBINATORIAL_SUFFIX);

	/**
	 * @param app application
	 * @param isForClassicCAS whether this is for the classic CAS
	 */
	public AutocompleteProvider(@NonNull App app, boolean isForClassicCAS) {
		this.app = app;
		this.isForClassicCAS = isForClassicCAS;
	}

	/**
	 * Adds a syntax filter.
	 * @param syntaxFilter a syntax filter.
	 */
	public void addSyntaxFilter(@NonNull SyntaxFilter syntaxFilter) {
		getEnglishCommandSyntax().addSyntaxFilter(syntaxFilter);
	}

	/**
	 * Removes a previously added syntax filter.
	 * @param syntaxFilter a syntax filter.
	 */
	public void removeSyntaxFilter(@NonNull SyntaxFilter syntaxFilter) {
		getEnglishCommandSyntax().removeSyntaxFilter(syntaxFilter);
	}

	/**
	 * Sets a filter to restrict operations in the completions.
	 * @param operationFilter an optional operation filter
	 */
	public void setOperationFilter(@Nullable OperationFilter operationFilter) {
		this.operationFilter = operationFilter;
	}

	/**
	 * @return syntaxes of the functions allowed by the operation filter, e.g. {@code sqrt( <x> )}
	 */
	public @NonNull List<String> getFunctionSyntaxes() {
		return app.getParserFunctions().getCompletions("", operationFilter);
	}

	/**
	 * @param localizedCommandName localized command
	 * @return syntaxes of a single command
	 */
	public List<String> getSyntaxes(String localizedCommandName) {
		ArrayList<String> syntaxes = new ArrayList<>();
		addSyntaxes(localizedCommandName, syntaxes);
		return syntaxes;
	}

	/**
	 * Take a list of commands and return all possible syntaxes for these
	 * commands
	 *
	 * @param commands
	 *            commands
	 * @return syntaxes
	 */
	public List<MatchedString> getSyntaxes(List<MatchedString> commands) {
		if (commands == null) {
			return null;
		}
		ArrayList<MatchedString> syntaxes = new ArrayList<>();
		for (MatchedString command : commands) {
			addSyntaxes(command, syntaxes);
		}
		return syntaxes;
	}

	private void addSyntaxes(MatchedString match, ArrayList<MatchedString> syntaxes) {
		String syntaxString = getSyntaxString(match.content());
		for (String syntax : syntaxString.split("\\n")) {
			syntaxes.add(new MatchedString(syntax, match.from(), match.to()));
		}
	}

	private void addSyntaxes(String localizedCommandName, ArrayList<String> syntaxes) {
		String syntaxString = getSyntaxString(localizedCommandName);
		for (String syntax : syntaxString.split("\\n")) {
			if (!syntax.isEmpty()) {
				syntaxes.add(syntax);
			}
		}
	}

	private String getSyntaxString(String localizedCommandName) {
		String internalCommandName = app.getInternalCommand(localizedCommandName);
		boolean englishOnly = internalCommandName == null && isFallbackCompletionAllowed();
		if (englishOnly) {
			internalCommandName = app.englishToInternal(localizedCommandName);
		}
		if (internalCommandName == null) {
			// not a built-in command, e.g. a custom tool (macro names are not localized)
			Macro macro = isCas() ? null : app.getKernel().getMacro(localizedCommandName);
			return macro == null ? "" : macro.toString();
		}
		if (functionAliasSyntaxes.containsKey(internalCommandName)) {
			return localizedCommandName + functionAliasSyntaxes.get(internalCommandName);
		}
		String syntaxString;
		if (isCas() || needsCasSyntaxString(internalCommandName)) {
			LocalizedCommandSyntax commandSyntax = app.getLocalization().getCommandSyntax();
			syntaxString = commandSyntax.getCommandSyntaxCAS(internalCommandName);
		} else {
			LocalizedCommandSyntax commandSyntax =
					englishOnly ? getEnglishCommandSyntax() : app.getLocalization().getCommandSyntax();
			AlgebraProcessor algebraProcessor = app.getKernel().getAlgebraProcessor();
			syntaxString =
					algebraProcessor.getSyntax(commandSyntax, internalCommandName, app.getSettings());
		}

		if (syntaxString == null || syntaxString.isEmpty()) {
			return "";
		}

		if (syntaxString.endsWith(Localization.syntaxCAS)
				|| syntaxString.endsWith(Localization.syntaxStr)) {
			Log.debug("Can't find syntax for: " + internalCommandName);
			return "";
		}
		return syntaxString;
	}

	private LocalizedCommandSyntax getEnglishCommandSyntax() {
		if (englishCommandSyntax == null) {
			englishCommandSyntax = new EnglishCommandSyntax(app.getLocalization());
		}
		return englishCommandSyntax;
	}

	private boolean needsCasSyntaxString(String internalCommandName) {
		return Commands.CSolve.name().equals(internalCommandName)
				|| Commands.CSolutions.name().equals(internalCommandName)
				|| Commands.NSolve.name().equals(internalCommandName)
				|| Commands.NSolutions.name().equals(internalCommandName)
				|| Commands.Solve.name().equals(internalCommandName)
				|| Commands.Solutions.name().equals(internalCommandName);
	}

	/**
	 * @return whether to allow English commands as well
	 */
	public boolean isFallbackCompletionAllowed() {
		return app.getLocalization().languageIs("zh");
	}

	/**
	 * @param curWord word to be completed
	 * @return stream of suggestions
	 */
	public Stream<Completion> getCompletions(String curWord) {
		String prefix = getPrefix(curWord);
		List<String> functionResults = app.getParserFunctions().getCompletions(prefix, operationFilter);
		Stream<Completion> completions = functionResults.stream()
				.map(function -> new Completion(
						getMatch(function, prefix),
						Collections.singletonList(function),
						ManualPage.OPERATORS,
						null));

		List<MatchedString> commandResults =
				getCommandDictionary().getCompletions(prefix.toLowerCase(Locale.ROOT));
		if (commandResults != null) {
			Stream<Completion> commandCompletions = commandResults.stream()
					.map(command -> new Completion(
							command,
							getSyntaxes(command.content()),
							ManualPage.COMMAND,
							app.getInternalCommand(command.content())));
			completions = Stream.concat(completions, commandCompletions);
		}

		return completions.filter(completion -> !completion.syntaxes.isEmpty());
	}

	/**
	 * Like {@link #getCompletions(String)}, but returns only the matched function and command
	 * names, in the same order, without looking up their syntaxes. Unlike
	 * {@link #getCompletions(String)}, commands without syntaxes are not skipped.
	 * @param curWord word to be completed
	 * @return stream of matched names
	 */
	public @NonNull Stream<MatchedString> getMatches(@NonNull String curWord) {
		String prefix = getPrefix(curWord);
		Stream<MatchedString> matches =
				app.getParserFunctions().getCompletions(prefix, operationFilter).stream()
						.map(function -> getMatch(function, prefix));
		List<MatchedString> commandResults =
				getCommandDictionary().getCompletions(prefix.toLowerCase(Locale.ROOT));
		return commandResults == null ? matches : Stream.concat(matches, commandResults.stream());
	}

	private static String getPrefix(String curWord) {
		int bracketIndex = curWord.indexOf('(');
		return bracketIndex > 0 ? curWord.substring(0, bracketIndex) : curWord;
	}

	private MatchedString getMatch(String function, String curWord) {
		return new MatchedString(function.split("\\(")[0], 0, curWord.length());
	}

	private boolean isCas() {
		return isForClassicCAS || app.getConfig().getVersion() == GeoGebraConstants.Version.CAS;
	}

	/**
	 * @return dictionary of the commands available for completion
	 */
	public LowerCaseDictionary getCommandDictionary() {
		return isCas() ? app.getCommandDictionaryCAS() : app.getCommandDictionary();
	}

	public static final class Completion {
		public final MatchedString match;
		public final List<String> syntaxes;
		public final @Nullable String helpPage;
		public final ManualPage helpType;

		/**
		 * Creates a Completion. Visible for testing only.
		 * @param match matched string
		 * @param syntaxes list of syntaxes
		 * @param helpType help type
		 * @param helpPage help page
		 */
		public Completion(
				MatchedString match,
				List<String> syntaxes,
				ManualPage helpType,
				@Nullable String helpPage) {
			this.match = match;
			this.syntaxes = syntaxes;
			this.helpPage = helpPage;
			this.helpType = helpType;
		}

		public MatchedString getMatch() {
			return match;
		}

		/**
		 * @return the completed command or function name
		 */
		public String getCommand() {
			return match.content();
		}

		public List<String> getSyntaxes() {
			return syntaxes;
		}

		public @Nullable String getHelpPage() {
			return helpPage;
		}

		public ManualPage getHelpType() {
			return helpType;
		}

		/**
		 * @return index of the first matched character in the command name
		 */
		public int getOffset() {
			return match.from();
		}

		@Override
		public String toString() {
			return match.content();
		}
	}
}
