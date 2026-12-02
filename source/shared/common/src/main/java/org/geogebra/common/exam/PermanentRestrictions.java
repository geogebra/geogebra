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

package org.geogebra.common.exam;

import org.geogebra.common.restrictions.Restrictions;
import org.geogebra.common.restrictions.RestrictionsController;
import org.jspecify.annotations.NonNull;
import org.jspecify.annotations.Nullable;

/**
 * Keeps the restrictions of an exam type applied outside of exams, for apps dedicated to a
 * single exam type (e.g., the Bayern Grafikrechner app).
 * <p>
 * Works like the web {@code featureSet} parameter: the restrictions are applied on the
 * {@link RestrictionsController} directly, without starting an exam. Exams are handled by the
 * {@link ExamController} as usual.
 * </p>
 * <ul>
 *     <li>Call {@link #apply()} once the active context of the {@link ExamController} is set
 *     (i.e., at app start), and register this object as {@link ExamListener}, so that the
 *     restrictions are applied again when the exam is exited.</li>
 *     <li>Start exams with {@link #startExam(ExamController, ExamOptions)}, so that the exam
 *     restrictions are not applied on top of these restrictions.</li>
 *     <li>Call {@link #reapplySettingsRestrictions()} after resetting the settings outside of
 *     exams (e.g., "New file").</li>
 * </ul>
 * @apiNote Assumes that the app has a single sub-app: when the active context changes (i.e., on a
 * sub-app switch), the {@link ExamController} treats any active restrictions as exam
 * restrictions.
 * @apiNote The {@code onApplied} callback must not keep the app alive (e.g., on iOS, capture the
 * app weakly if the app holds this object), to avoid a reference cycle.
 */
public final class PermanentRestrictions implements ExamListener {

	private final @NonNull ExamType examType;
	private final @NonNull RestrictionsController restrictionsController;
	private final @NonNull Runnable onApplied;
	private @Nullable Restrictions restrictions;

	/**
	 * @param examType The exam type whose restrictions are applied.
	 * @param restrictionsController The restrictions controller.
	 * @param onApplied Called after the restrictions were applied, e.g., to mark the app as saved
	 * (applying the restrictions re-initializes the undo info, which marks the app as unsaved).
	 */
	public PermanentRestrictions(
			@NonNull ExamType examType,
			@NonNull RestrictionsController restrictionsController,
			@NonNull Runnable onApplied) {
		this.examType = examType;
		this.restrictionsController = restrictionsController;
		this.onApplied = onApplied;
	}

	/**
	 * @return The exam type whose restrictions are applied.
	 */
	public @NonNull ExamType getExamType() {
		return examType;
	}

	/**
	 * @return Whether the restrictions are currently applied (false during exams).
	 */
	public boolean isApplied() {
		return restrictions != null;
	}

	/**
	 * Applies the restrictions. Does nothing if they are already applied.
	 */
	public void apply() {
		if (restrictions != null) {
			return;
		}
		// a new instance each time, as for exams
		Restrictions newRestrictions = examType.createRestrictions();
		restrictionsController.applyRestrictions(newRestrictions);
		restrictions = newRestrictions;
		onApplied.run();
	}

	/**
	 * Removes the restrictions. Does nothing if they are not applied.
	 */
	public void remove() {
		if (restrictions == null) {
			return;
		}
		restrictionsController.removeRestrictions();
		restrictionsController.resetRestrictions();
		restrictions = null;
	}

	/**
	 * Removes the restrictions and starts an exam of the exam type (the exam applies its own
	 * restrictions). The restrictions are applied again when the exam is exited, if this object
	 * is registered as {@link ExamListener}.
	 * @param examController The exam controller.
	 * @param options Additional exam options (optional).
	 */
	public void startExam(@NonNull ExamController examController, @Nullable ExamOptions options) {
		remove();
		examController.startExam(examType, options);
	}

	/**
	 * Re-applies the settings restrictions (e.g., after "New file", which resets the settings).
	 * Does nothing if the restrictions are not applied.
	 */
	public void reapplySettingsRestrictions() {
		if (restrictions != null) {
			restrictions.reapplySettingsRestrictions();
		}
	}

	@Override
	public void examStateChanged(@NonNull ExamState newState) {
		// ExamController.exitExam() switches to IDLE after removing the exam restrictions
		if (newState == ExamState.IDLE) {
			apply();
		}
	}
}
