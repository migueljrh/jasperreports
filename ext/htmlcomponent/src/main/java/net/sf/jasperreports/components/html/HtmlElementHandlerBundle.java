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

import net.sf.jasperreports.components.html.export.HtmlElementDocxHandler;
import net.sf.jasperreports.components.html.export.HtmlElementGraphics2DHandler;
import net.sf.jasperreports.components.html.export.HtmlElementHtmlHandler;
import net.sf.jasperreports.components.html.export.HtmlElementOdsHandler;
import net.sf.jasperreports.components.html.export.HtmlElementOdtHandler;
import net.sf.jasperreports.components.html.export.HtmlElementPdfHandler;
import net.sf.jasperreports.components.html.export.HtmlElementPptxHandler;
import net.sf.jasperreports.components.html.export.HtmlElementRtfHandler;
import net.sf.jasperreports.components.html.export.HtmlElementXlsHandler;
import net.sf.jasperreports.components.html.export.HtmlElementXlsxHandler;
import net.sf.jasperreports.components.html.export.HtmlElementXmlHandler;
import net.sf.jasperreports.engine.export.GenericElementHandler;
import net.sf.jasperreports.engine.export.GenericElementHandlerBundle;
import net.sf.jasperreports.engine.export.HtmlExporter;
import net.sf.jasperreports.engine.export.JRGraphics2DExporter;
import net.sf.jasperreports.engine.export.JRRtfExporter;
import net.sf.jasperreports.engine.export.JRXmlExporter;
import net.sf.jasperreports.engine.export.oasis.JROdsExporter;
import net.sf.jasperreports.engine.export.oasis.JROdtExporter;
import net.sf.jasperreports.engine.export.ooxml.JRDocxExporter;
import net.sf.jasperreports.engine.export.ooxml.JRPptxExporter;
import net.sf.jasperreports.engine.export.ooxml.JRXlsxExporter;
import net.sf.jasperreports.pdf.JRPdfExporter;
import net.sf.jasperreports.poi.export.JRXlsExporter;

/**
 * Export handlers for the HTML generic print element.
 * <p>
 * The namespace and name are the same as in JasperReports 6
 * ({@value #NAMESPACE}, {@value #NAME}), so that reports which use a generic
 * element of this type directly are also rendered.
 */
public final class HtmlElementHandlerBundle implements GenericElementHandlerBundle
{
	public static final String NAMESPACE = "http://jasperreports.sourceforge.net/jasperreports/html";
	public static final String NAME = "htmlelement";

	private static final HtmlElementHandlerBundle INSTANCE = new HtmlElementHandlerBundle();

	public static HtmlElementHandlerBundle getInstance()
	{
		return INSTANCE;
	}

	private HtmlElementHandlerBundle()
	{
	}

	@Override
	public String getNamespace()
	{
		return NAMESPACE;
	}

	@Override
	public GenericElementHandler getHandler(String elementName, String exporterKey)
	{
		if (!NAME.equals(elementName))
		{
			return null;
		}

		if (JRPdfExporter.PDF_EXPORTER_KEY.equals(exporterKey))
		{
			return HtmlElementPdfHandler.getInstance();
		}
		if (HtmlExporter.HTML_EXPORTER_KEY.equals(exporterKey))
		{
			return HtmlElementHtmlHandler.getInstance();
		}
		if (JRXlsExporter.XLS_EXPORTER_KEY.equals(exporterKey))
		{
			return HtmlElementXlsHandler.getInstance();
		}
		if (JRGraphics2DExporter.GRAPHICS2D_EXPORTER_KEY.equals(exporterKey))
		{
			return HtmlElementGraphics2DHandler.getInstance();
		}
		if (JRDocxExporter.DOCX_EXPORTER_KEY.equals(exporterKey))
		{
			return HtmlElementDocxHandler.getInstance();
		}
		if (JRPptxExporter.PPTX_EXPORTER_KEY.equals(exporterKey))
		{
			return HtmlElementPptxHandler.getInstance();
		}
		if (JRXlsxExporter.XLSX_EXPORTER_KEY.equals(exporterKey))
		{
			return HtmlElementXlsxHandler.getInstance();
		}
		if (JRRtfExporter.RTF_EXPORTER_KEY.equals(exporterKey))
		{
			return HtmlElementRtfHandler.getInstance();
		}
		if (JROdtExporter.ODT_EXPORTER_KEY.equals(exporterKey))
		{
			return HtmlElementOdtHandler.getInstance();
		}
		if (JROdsExporter.ODS_EXPORTER_KEY.equals(exporterKey))
		{
			return HtmlElementOdsHandler.getInstance();
		}
		if (JRXmlExporter.XML_EXPORTER_KEY.equals(exporterKey))
		{
			return HtmlElementXmlHandler.getInstance();
		}
		return null;
	}
}
