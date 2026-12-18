/*
 * JasperReports - Free Java Reporting Library.
 * Copyright (C) 2001 - 2023 Cloud Software Group, Inc. All rights reserved.
 * http://www.jaspersoft.com
 *
 * Unless you have purchased a commercial license agreement from Jaspersoft,
 * the following license terms apply:
 *
 * This program is part of JasperReports.
 *
 * JasperReports is free software: you can redistribute it and/or modify
 * it under the terms of the GNU Lesser General Public License as published by
 * the Free Software Foundation, either version 3 of the License, or
 * (at your option) any later version.
 *
 * JasperReports is distributed in the hope that it will be useful,
 * but WITHOUT ANY WARRANTY; without even the implied warranty of
 * MERCHANTABILITY or FITNESS FOR A PARTICULAR PURPOSE. See the
 * GNU Lesser General Public License for more details.
 *
 * You should have received a copy of the GNU Lesser General Public License
 * along with JasperReports. If not, see <http://www.gnu.org/licenses/>.
 */
package net.sf.jasperreports.components.html;

import net.sf.jasperreports.engine.JRPropertiesHolder;
import net.sf.jasperreports.engine.JRPropertiesUtil;

/**
 * Configuration properties of the {@link HtmlComponent}.
 * <p>
 * Properties are looked up on the component element first, then on the report
 * (main dataset), then in the global configuration (jasperreports.properties),
 * the same way as the Jaspersoft Pro HTML component does.
 */
public final class HtmlComponentProperties
{
	/* ---- Properties of the Jaspersoft Pro HTML component (same names, for compatibility) ---- */

	private static final String PRO_PREFIX = "com.jaspersoft.jasperreports.html.component.";

	/**
	 * Allows JavaScript in the HTML content. Default {@code false}: {@code <script>} blocks are removed
	 * (in {@link HtmlComponentMode#PRO} mode) and the HTML export iframe does not allow scripts.
	 */
	public static final String PROPERTY_ALLOW_JAVASCRIPT = PRO_PREFIX + "allow.javascript";

	/**
	 * Resolution (DPI) of the images produced for the export formats that need a raster image
	 * (XLS, XLSX, DOCX, PPTX, RTF, ODT, ODS). Default {@value #DEFAULT_IMAGE_DPI} in {@link HtmlComponentMode#PRO} mode.
	 */
	public static final String PROPERTY_IMAGE_DPI = PRO_PREFIX + "image.dpi";

	/**
	 * Comma separated list of the HTML elements that are kept (OWASP Java HTML Sanitizer, elements only, no attributes).
	 */
	public static final String PROPERTY_ALLOWED_ELEMENTS = PRO_PREFIX + "allowed.elements";

	/**
	 * Class that provides an OWASP {@code PolicyFactory} used to sanitize the HTML content.
	 * The class must have a public no-argument constructor and a public {@code getPolicyFactory()} method,
	 * for instance by implementing {@link HtmlPolicyFactoryProvider}. Classes written for the Jaspersoft Pro
	 * HTML component are also supported.
	 */
	public static final String PROPERTY_POLICY_FACTORY_PROVIDER = PRO_PREFIX + "policy.factory.provider";

	/* ---- Properties of this component ---- */

	private static final String PREFIX = JRPropertiesUtil.PROPERTY_PREFIX + "html.component.";

	/**
	 * Rendering mode: {@code legacy} (JasperReports 6 behaviour, set by the JRXML converter) or {@code pro} (default).
	 */
	public static final String PROPERTY_MODE = PREFIX + "mode";

	/**
	 * How the HTML is written in the HTML export: {@code iframe} (default, sandboxed iframe that isolates the content
	 * from the page) or {@code div} (content inserted directly in the page, as in JasperReports 6).
	 */
	public static final String PROPERTY_HTML_EXPORT = PREFIX + "html.export";

	/**
	 * Comma separated list of the URL schemes the server is allowed to load (URL content and images in the HTML).
	 * Default {@value #DEFAULT_ALLOWED_URL_SCHEMES}.
	 */
	public static final String PROPERTY_ALLOWED_URL_SCHEMES = PREFIX + "allowed.url.schemes";

	/**
	 * Whether the server may load external resources referenced by the HTML (images) when rendering it
	 * for PDF, images and office formats. Default {@code true}.
	 */
	public static final String PROPERTY_EXTERNAL_RESOURCES = PREFIX + "external.resources";

	/** Connect timeout in milliseconds when the server loads a URL. Default {@value #DEFAULT_CONNECT_TIMEOUT}. */
	public static final String PROPERTY_URL_CONNECT_TIMEOUT = PREFIX + "url.connect.timeout";

	/** Read timeout in milliseconds when the server loads a URL. Default {@value #DEFAULT_READ_TIMEOUT}. */
	public static final String PROPERTY_URL_READ_TIMEOUT = PREFIX + "url.read.timeout";

	/** Maximum size in bytes of a loaded URL content. Default {@value #DEFAULT_URL_MAX_SIZE}. */
	public static final String PROPERTY_URL_MAX_SIZE = PREFIX + "url.max.size";

	/**
	 * Renderer used for PDF, images and office formats in {@link HtmlComponentMode#PRO} mode:
	 * {@code auto} (default: Chrome headless if it is available, otherwise Swing),
	 * {@code chrome} or {@code swing}. Legacy (JasperReports 6) reports always use Swing.
	 * With Chrome, the content is rendered like in a browser and flows over several pages.
	 */
	public static final String PROPERTY_RENDERER = PREFIX + "renderer";

	/**
	 * Path of the Chrome/Chromium executable. If not set, {@code net.sf.jasperreports.chrome.executable.path}
	 * is used, then the usual installation paths are searched.
	 */
	public static final String PROPERTY_CHROME_PATH = PREFIX + "chrome.path";

	/**
	 * Starts Chrome with {@code --no-sandbox}. Needed when the server runs as root (Linux, Docker).
	 * Default {@code false}.
	 */
	public static final String PROPERTY_CHROME_NO_SANDBOX = PREFIX + "chrome.no.sandbox";

	/** Maximum time in milliseconds for one Chrome rendering. Default {@value #DEFAULT_CHROME_TIMEOUT}. */
	public static final String PROPERTY_CHROME_TIMEOUT = PREFIX + "chrome.timeout";

	/** Maximum number of Chrome processes running at the same time. Default {@value #DEFAULT_CHROME_MAX_PROCESSES}. */
	public static final String PROPERTY_CHROME_MAX_PROCESSES = PREFIX + "chrome.max.processes";

	/**
	 * With the Chrome renderer, the PDF export contains the content as vector graphics with real,
	 * selectable text (Chrome prints it to PDF), instead of an image. Default {@code true}.
	 * Set to {@code false} to get an image (resolution {@link #PROPERTY_IMAGE_DPI}) in the PDF.
	 */
	public static final String PROPERTY_PDF_VECTOR = PREFIX + "pdf.vector";

	public static final String RENDERER_AUTO = "auto";
	public static final String RENDERER_CHROME = "chrome";
	public static final String RENDERER_SWING = "swing";

	public static final int DEFAULT_CHROME_TIMEOUT = 30000;
	public static final int DEFAULT_CHROME_MAX_PROCESSES = 2;

	public static final String HTML_EXPORT_IFRAME = "iframe";
	public static final String HTML_EXPORT_DIV = "div";

	public static final int DEFAULT_IMAGE_DPI = 144;
	public static final String DEFAULT_ALLOWED_URL_SCHEMES = "http,https";
	public static final int DEFAULT_CONNECT_TIMEOUT = 5000;
	public static final int DEFAULT_READ_TIMEOUT = 10000;
	public static final int DEFAULT_URL_MAX_SIZE = 5 * 1024 * 1024;

	private HtmlComponentProperties()
	{
	}

	/**
	 * Looks up a property on the given holders (in order) and then in the global configuration.
	 */
	public static String getProperty(JRPropertiesUtil propertiesUtil, String name, JRPropertiesHolder... holders)
	{
		String value = propertiesUtil.getProperty(name, holders);
		if (value == null)
		{
			value = propertiesUtil.getProperty(name);
		}
		return value == null || value.trim().isEmpty() ? null : value.trim();
	}

	public static boolean getBooleanProperty(JRPropertiesUtil propertiesUtil, String name, boolean defaultValue,
			JRPropertiesHolder... holders)
	{
		String value = getProperty(propertiesUtil, name, holders);
		return value == null ? defaultValue : Boolean.parseBoolean(value);
	}

	public static int getIntegerProperty(JRPropertiesUtil propertiesUtil, String name, int defaultValue,
			JRPropertiesHolder... holders)
	{
		String value = getProperty(propertiesUtil, name, holders);
		if (value == null)
		{
			return defaultValue;
		}
		try
		{
			return Integer.parseInt(value);
		}
		catch (NumberFormatException e)
		{
			return defaultValue;
		}
	}
}
