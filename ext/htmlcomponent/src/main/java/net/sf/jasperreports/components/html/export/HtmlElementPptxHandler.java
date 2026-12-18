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
package net.sf.jasperreports.components.html.export;

import net.sf.jasperreports.components.html.util.HtmlPrintElementUtils;
import net.sf.jasperreports.engine.JRGenericPrintElement;
import net.sf.jasperreports.engine.JRPrintImage;
import net.sf.jasperreports.engine.JRRuntimeException;
import net.sf.jasperreports.engine.export.ooxml.GenericElementPptxHandler;
import net.sf.jasperreports.engine.export.ooxml.JRPptxExporter;
import net.sf.jasperreports.engine.export.ooxml.JRPptxExporterContext;

/**
 * PPTX export handler: the HTML is exported as an image.
 */
public class HtmlElementPptxHandler implements GenericElementPptxHandler
{
	private static final HtmlElementPptxHandler INSTANCE = new HtmlElementPptxHandler();

	public static HtmlElementPptxHandler getInstance()
	{
		return INSTANCE;
	}

	@Override
	public void exportElement(JRPptxExporterContext exporterContext, JRGenericPrintElement element)
	{
		try
		{
			JRPptxExporter exporter = (JRPptxExporter) exporterContext.getExporterRef();
			JRPrintImage image = HtmlPrintElementUtils.getHtmlPrintElement(exporterContext.getJasperReportsContext())
					.createImageFromElement(exporterContext.getJasperReportsContext(), element, true);
			exporter.exportImage(image);
		}
		catch (Exception e)
		{
			throw new JRRuntimeException(e);
		}
	}

	@Override
	public boolean toExport(JRGenericPrintElement element)
	{
		return true;
	}
}
