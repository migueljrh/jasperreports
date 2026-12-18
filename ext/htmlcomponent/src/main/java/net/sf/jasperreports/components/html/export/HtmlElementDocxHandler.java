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
import net.sf.jasperreports.engine.export.JRExporterGridCell;
import net.sf.jasperreports.engine.export.ooxml.GenericElementDocxHandler;
import net.sf.jasperreports.engine.export.ooxml.JRDocxExporter;
import net.sf.jasperreports.engine.export.ooxml.JRDocxExporterContext;

/**
 * DOCX export handler: the HTML is exported as an image.
 */
public class HtmlElementDocxHandler implements GenericElementDocxHandler
{
	private static final HtmlElementDocxHandler INSTANCE = new HtmlElementDocxHandler();

	public static HtmlElementDocxHandler getInstance()
	{
		return INSTANCE;
	}

	@Override
	public void exportElement(JRDocxExporterContext exporterContext, JRGenericPrintElement element, JRExporterGridCell gridCell)
	{
		try
		{
			JRDocxExporter exporter = (JRDocxExporter) exporterContext.getExporterRef();
			JRPrintImage image = HtmlPrintElementUtils.getHtmlPrintElement(exporterContext.getJasperReportsContext())
					.createImageFromElement(exporterContext.getJasperReportsContext(), element, true);
			exporter.exportImage(exporterContext.getTableHelper(), image, gridCell);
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
