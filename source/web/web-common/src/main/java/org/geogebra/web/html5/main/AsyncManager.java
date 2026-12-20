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

package org.geogebra.web.html5.main;

import java.util.ArrayList;
import java.util.List;

import org.geogebra.common.kernel.commands.CommandDispatcher;
import org.geogebra.common.kernel.commands.CommandNotLoadedError;
import org.geogebra.common.main.AsyncManagerI;
import org.geogebra.common.plugin.LineAwareErrorCollector;
import org.geogebra.common.util.debug.Log;

import elemental2.core.JsArray;
import elemental2.promise.Promise.PromiseExecutorCallbackFn.RejectCallbackFn;
import elemental2.promise.Promise.PromiseExecutorCallbackFn.ResolveCallbackFn;
import jsinterop.base.JsPropertyMap;

/**
 * Async modules manager
 *
 * @author Agoston
 */
public class AsyncManager implements AsyncManagerI {

	/**
	 * Preload all but discrete and steps
	 */
	private static final AsyncModule[] defaultPreload = {
		AsyncModule.ADVANCED,
		AsyncModule.PROVER,
		AsyncModule.SCRIPTING,
		AsyncModule.STATS,
		AsyncModule.CAS,
		AsyncModule.SPATIAL
	};

	private final AppW app;

	private final List<Runnable> callbacks;
	private boolean callbackRunning;

	/**
	 * @param app Application
	 */
	public AsyncManager(AppW app) {
		this.app = app;
		callbacks = new ArrayList<>();
	}

	@Override
	public void scheduleCallback(Runnable callback) {
		callbacks.add(callback);
		onResourceLoaded(null);
	}

	/**
	 * @param callback callback to run -- may throw if a chunk is not loaded yet
	 * @param onFail handler to run if {@code callback} throws
	 */
	public void scheduleCallback(Runnable callback, Runnable onFail) {
		callbacks.add(callback);
		onResourceLoaded(onFail);
	}

	/**
	 * Check if all modules are loaded. If not, throw error and
	 * ensure they will be before the next async callback is evaluated
	 */
	public void loadAllCommands() {
		try {
			final CommandDispatcher cmdDispatcher =
					app.getKernel().getAlgebraProcessor().getCmdDispatcher();

			cmdDispatcher.getScriptingCommandProcessorFactory();
			cmdDispatcher.getAdvancedCommandProcessorFactory();
			cmdDispatcher.getStatsCommandProcessorFactory();
			cmdDispatcher.getProverCommandProcessorFactory();
			cmdDispatcher.getCASCommandProcessorFactory();
			cmdDispatcher.getSpatialCommandProcessorFactory();
		} catch (CommandNotLoadedError e) {
			ensureModulesLoaded(null);
			throw e;
		}
	}

	/**
	 * Ensure that all the specified modules are loaded before
	 * any other code inside async callback is run
	 * @param modules modules to preload
	 *                   (null -&gt; preload all specified in defaultPreload)
	 */
	public void ensureModulesLoaded(String[] modules) {
		final AsyncModule[] preload = modules == null ? defaultPreload : parse(modules);
		for (AsyncModule module : preload) {
			module.prefetch();
		}
		Runnable r = () -> ensureAvailable(preload, null);

		callbacks.add(0, r);
	}

	private void ensureAvailable(AsyncModule[] modules, Runnable callback) {
		for (AsyncModule module : modules) {
			final CommandDispatcher cmdDispatcher =
					app.getKernel().getAlgebraProcessor().getCmdDispatcher();
			switch (module) {
				case DISCRETE:
					cmdDispatcher.getDiscreteCommandProcessorFactory();
					break;
				case SCRIPTING:
					cmdDispatcher.getScriptingCommandProcessorFactory();
					break;
				case ADVANCED:
					cmdDispatcher.getAdvancedCommandProcessorFactory();
					break;
				case STATS:
					cmdDispatcher.getStatsCommandProcessorFactory();
					break;
				case PROVER:
					cmdDispatcher.getProverCommandProcessorFactory();
					break;
				case CAS:
					cmdDispatcher.getCASCommandProcessorFactory();
					break;
				case SPATIAL:
					cmdDispatcher.getSpatialCommandProcessorFactory();
					break;
				case GIAC:
					app.getKernel().getGeoGebraCAS().initCurrentCAS();
				default:
					Log.debug("Trying to preload nonexistent module: " + module);
			}
		}
		if (callback != null) {
			callback.run();
		}
	}

	/**
	 * @param callback runs after all chunks are loaded
	 * @param modules list of chunk names, see {@link AsyncModule}
	 */
	public void prefetch(Runnable callback, String... modules) {
		final AsyncModule[] preload = parse(modules);
		for (AsyncModule module : preload) {
			module.prefetch();
		}
		runOrSchedule(() -> ensureAvailable(preload, callback));
	}

	private static AsyncModule[] parse(String[] modules) {
		ArrayList<AsyncModule> parsed = new ArrayList<>();
		for (String name : modules) {
			AsyncModule module = AsyncModule.parseOrNull(name);
			if (module != null) {
				parsed.add(module);
			}
		}
		return parsed.toArray(new AsyncModule[0]);
	}

	/**
	 * Asynchronously evaluate a command
	 *
	 * @param command
	 *            command to evaluate
	 * @param onSuccess
	 *            function to be called when the execution succeeds
	 * @param onFailure
	 *            function to be called when the execution fails
	 */
	public void asyncEvalCommand(
			final String command, ResolveCallbackFn<String> onSuccess, RejectCallbackFn onFailure) {
		Runnable r = () -> {
			try {
				getGgbApi().evalCommand(command);
				if (onSuccess != null) {
					onSuccess.onInvoke("");
				}
			} catch (Exception e) {
				if (onFailure != null) {
					onFailure.onInvoke(e);
				}
			}
		};

		scheduleCallback(r);
	}

	/**
	 * Asynchronously evaluate a command
	 * @param command command to evaluate
	 * @param onSuccess function to be called when the execution succeeds
	 *                     (with the labels of the created Geos)
	 * @param onFailure function to be called if the execution fails
	 */
	public void asyncEvalCommandGetLabels(
			final String command, ResolveCallbackFn<String> onSuccess, RejectCallbackFn onFailure) {
		Runnable r = () -> {
			try {
				onSuccess.onInvoke(getGgbApi().evalCommandGetLabels(command));
			} catch (Exception e) {
				onFailure.onInvoke(e);
			}
		};

		scheduleCallback(r);
	}

	/**
	 * @param command expression or command
	 * @param onResolve called when evaluation finishes, receives {labels:string[], error:string}
	 */
	public void evaluate(final String command, ResolveCallbackFn<Object> onResolve) {
		Runnable r = () -> {
			try {

				LineAwareErrorCollector errorHandler = new LineAwareErrorCollector();
				List<String> labels = getGgbApi().evalCommandGetLabelList(command, errorHandler);

				onResolve.onInvoke(JsPropertyMap.of(
						"labels", new JsArray<>(labels.toArray()), "error", errorHandler.getAllErrors()));
			} catch (Exception e) {
				onResolve.onInvoke(JsPropertyMap.of("labels", new JsArray<>(), "error", e.getMessage()));
			}
		};

		scheduleCallback(r);
	}

	/**
	 * @return API object
	 */
	protected GgbAPIW getGgbApi() {
		return app.getGgbApi();
	}

	/**
	 * Split module has finished loading: try to run scheduled
	 * callbacks, until all of them have succeeded, or one requires
	 * additional modules
	 */
	public void onResourceLoaded(Runnable onFail) {
		while (callbacks.size() > 0) {
			try {
				callbackRunning = true;
				callbacks.get(0).run();
				if (!callbacks.isEmpty()) {
					callbacks.remove(0);
				}
			} catch (CommandNotLoadedError e) {
				if (onFail != null) {
					onFail.run();
				}
				break;
			} finally {
				callbackRunning = false;
			}
		}
	}

	/**
	 * If we're already inside a callback, just run it, otherwise schedule it.
	 * @param callback callback
	 */
	public void runOrSchedule(Runnable callback) {
		if (callbackRunning) {
			callback.run();
		} else {
			scheduleCallback(callback);
		}
	}
}
