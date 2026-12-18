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
package net.sf.jasperreports.components.html.util;

import java.awt.Dimension;

import net.sf.jasperreports.engine.DefaultJasperReportsContext;
import net.sf.jasperreports.engine.JRComponentElement;
import net.sf.jasperreports.engine.JRException;
import net.sf.jasperreports.engine.JRGenericPrintElement;
import net.sf.jasperreports.engine.JRPrintImage;
import net.sf.jasperreports.engine.JasperReportsContext;

/**
 * Renders the HTML content of an HTML element as an image.
 */
public interface HtmlPrintElement
{
	String PARAMETER_HTML_CONTENT = "htmlContent";
	String PARAMETER_SCALE_TYPE = "scaleType";
	String PARAMETER_HORIZONTAL_ALIGN = "horizontalAlign";
	String PARAMETER_VERTICAL_ALIGN = "verticalAlign";
	String PARAMETER_CLIP_ON_OVERFLOW = "clipOnOverflow";
	String BUILTIN_PARAMETER_HAS_OVERFLOWED = "hasOverflowed";

	/** URL of the content, when the content expression returned a {@link java.net.URL}. */
	String PARAMETER_HTML_URL = "htmlUrl";
	/** Rendering mode ({@code legacy} or {@code pro}). */
	String PARAMETER_MODE = "htmlMode";
	/** Whether JavaScript is allowed (Boolean). */
	String PARAMETER_ALLOW_JAVASCRIPT = "allowJavascript";
	/** Resolution of raster images (Integer), null for vector rendering. */
	String PARAMETER_IMAGE_DPI = "imageDpi";
	/** HTML export mode ({@code iframe} or {@code div}). */
	String PARAMETER_HTML_EXPORT = "htmlExport";
	/** Allowed URL schemes for resources loaded by the server. */
	String PARAMETER_ALLOWED_URL_SCHEMES = "allowedUrlSchemes";
	/** Whether the server may load external resources (Boolean). */
	String PARAMETER_EXTERNAL_RESOURCES = "externalResources";
	/** Renderer for PDF, images and office formats ({@code chrome} or {@code swing}). */
	String PARAMETER_RENDERER = "htmlRenderer";
	/** Vertical offset (Integer, pixels) of this part of a multi-page element in the HTML document. */
	String PARAMETER_PART_Y = "htmlPartY";
	/** Whether the PDF export uses vector content printed by Chrome (Boolean). */
	String PARAMETER_PDF_VECTOR = "htmlPdfVector";

	JRPrintImage createImageFromElement(JRGenericPrintElement element) throws JRException;

	/**
	 * Creates the image of an HTML print element.
	 *
	 * @param raster true for export formats that need a raster image; the resolution
	 * {@link #PARAMETER_IMAGE_DPI} is then used, if set on the element
	 */
	default JRPrintImage createImageFromElement(JasperReportsContext jasperReportsContext,
			JRGenericPrintElement element, boolean raster) throws JRException
	{
		return createImageFromElement(element);
	}

	JRPrintImage createImageFromComponentElement(JRComponentElement componentElement) throws JRException;

	Dimension getComputedSize(JRGenericPrintElement element);

	/**
	 * Computes the preferred size of the HTML content of an element.
	 */
	default Dimension getComputedSize(JasperReportsContext jasperReportsContext, JRGenericPrintElement element)
	{
		return getComputedSize(element);
	}

	static JasperReportsContext context(JasperReportsContext jasperReportsContext)
	{
		return jasperReportsContext == null ? DefaultJasperReportsContext.getInstance() : jasperReportsContext;
	}
}
