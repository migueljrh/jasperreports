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

import net.sf.jasperreports.components.html.util.HtmlPrintElement;
import net.sf.jasperreports.components.html.util.HtmlPrintElementUtils;
import net.sf.jasperreports.engine.JRComponentElement;
import net.sf.jasperreports.engine.JRPrintElement;
import net.sf.jasperreports.engine.component.ComponentDesignConverter;
import net.sf.jasperreports.engine.convert.ReportConverter;

/**
 * Converts an {@link HtmlComponent} to a print element for the design preview.
 */
public class HtmlComponentDesignConverter implements ComponentDesignConverter
{
	@Override
	public JRPrintElement convert(ReportConverter reportConverter, JRComponentElement element)
	{
		if (element.getComponent() == null)
		{
			return null;
		}

		try
		{
			HtmlPrintElement htmlPrintElement = HtmlPrintElementUtils.getHtmlPrintElement(reportConverter.getJasperReportsContext());
			return htmlPrintElement.createImageFromComponentElement(element);
		}
		catch (Exception e)
		{
			return null;
		}
	}
}
