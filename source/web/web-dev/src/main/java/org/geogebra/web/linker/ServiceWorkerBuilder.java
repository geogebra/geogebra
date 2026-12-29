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

package org.geogebra.web.linker;

import java.io.InputStream;

import org.geogebra.common.GeoGebraConstants;
import org.geogebra.common.util.debug.Log;

import com.google.gwt.core.ext.LinkerContext;
import com.google.gwt.core.ext.TreeLogger;
import com.google.gwt.core.ext.TreeLogger.Type;
import com.google.gwt.core.ext.linker.Artifact;
import com.google.gwt.core.ext.linker.ArtifactSet;
import com.google.gwt.core.ext.linker.EmittedArtifact;

/**
 * Generates code of the service worker using worker_template.js
 *
 * @author Zbynek
 */
public class ServiceWorkerBuilder {

	private static final String CAS_CHUNK_FILENAME = "13.nocache.js";
	private static final String[] SKIP_RESOURCE_SUFFIXES = {
		"symbolMap",
		".xml.gz",
		"rpc.log",
		"gwt.rpc",
		"manifest.txt",
		"rpcPolicyManifest",
		"cssmap",
		"MANIFEST.MF",
		".txt",
		".php",
		"README",
		"COPYING",
		"LICENSE",
		"oauthWindow.html",
		"windowslive.html",
		"devmode.js",
		"js/properties_",
		CAS_CHUNK_FILENAME
	};
	private final LinkerContext context;
	private final TreeLogger logger;
	private final ArtifactSet artifacts;

	/**
	 * @param context
	 *            linker context
	 * @param artifacts
	 *            artifacts
	 * @param logger
	 *            logger
	 */
	public ServiceWorkerBuilder(LinkerContext context, ArtifactSet artifacts, TreeLogger logger) {
		this.context = context;
		this.artifacts = artifacts;
		this.logger = logger;
	}

	/**
	 * @param version
	 *            GeoGebra version in CDN (either "latest" or full version
	 *            number)
	 * @return service worker content
	 */
	public String getWorkerCode(String version) {
		StringBuilder allResourcesSb = new StringBuilder();
		if (artifacts != null) {
			StringBuilder publicSourcesSb =
					getAllCacheableArtifactsAsPartialJSON(artifacts, getModuleUrl(version));

			String[] cacheExtraFiles = AppCacheLinkerSettings.otherCachedFiles();
			allResourcesSb.append(publicSourcesSb);
			for (String staticFile : cacheExtraFiles) {
				allResourcesSb.append(",\n    \"");
				allResourcesSb.append(staticFile);
				allResourcesSb.append("\"");
			}
		}

		return buildManifest(allResourcesSb, logger);
	}

	private static StringBuilder getAllCacheableArtifactsAsPartialJSON(
			ArtifactSet artifacts, String moduleUrl) {
		StringBuilder publicSourcesSb = new StringBuilder();
		for (Artifact<?> artifact : artifacts) {
			if (artifact instanceof EmittedArtifact) {
				EmittedArtifact ea = (EmittedArtifact) artifact;
				String pathName = ea.getPartialPath();
				if (!skipResource(pathName)) {
					if (publicSourcesSb.length() > 0) {
						publicSourcesSb.append(",\n    ");
					}
					publicSourcesSb.append("\"");
					publicSourcesSb.append(moduleUrl);
					publicSourcesSb.append(pathName.replace("\\", "/"));
					publicSourcesSb.append("\"");
				}
			}
		}
		return publicSourcesSb;
	}

	private static boolean skipResource(String pathName) {
		for (String suffix : SKIP_RESOURCE_SUFFIXES) {
			if (pathName.endsWith(suffix)) {
				return true;
			}
		}
		return false;
	}

	private String getModuleUrl(String version) {
		return "https://www.geogebra.org/apps/" + version + "/" + context.getModuleName() + "/";
	}

	private static String buildManifest(StringBuilder allResourcesSb, TreeLogger logger) {
		// we have to generate this unique id because the resources can change
		// but the hashed cache.html files can remain the same. build cache list
		String id = GeoGebraConstants.VERSION_STRING + ":" + System.currentTimeMillis();
		String template = readTemplateAsString(logger);
		String sworkerContent =
				template.replace("%URLS%", allResourcesSb.toString()).replace("%ID%", id);
		return sworkerContent;
	}

	private static String readTemplateAsString(TreeLogger logger) {
		StringBuilder sb = new StringBuilder();

		// Create the manifest as a new artifact and return it:
		try (InputStream s =
				AppCacheLinker.class.getResourceAsStream("/org/geogebra/web/worker_template.js")) {
			byte[] contents = new byte[1024];
			int bytesRead = 0;
			while ((bytesRead = s.read(contents)) != -1) {
				sb.append(new String(contents, 0, bytesRead));
			}
			// fbr.close();
		} catch (Exception e) {
			Log.debug(e);
			logger.log(Type.ERROR, e.getMessage());
		}
		return sb.toString();
	}
}
