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

import java.net.URL;

import org.apache.commons.logging.Log;
import org.apache.commons.logging.LogFactory;

import com.lowagie.text.pdf.PdfContentByte;
import com.lowagie.text.pdf.PdfImportedPage;
import com.lowagie.text.pdf.PdfReader;
import com.lowagie.text.pdf.PdfWriter;

import net.sf.jasperreports.components.html.util.ChromeHtmlRenderer;
import net.sf.jasperreports.components.html.util.HtmlPrintElement;
import net.sf.jasperreports.components.html.util.HtmlUrlLoader;
import net.sf.jasperreports.engine.JasperReportsContext;
import net.sf.jasperreports.engine.base.JRBasePrintImage;

import net.sf.jasperreports.components.html.util.HtmlPrintElementUtils;
import net.sf.jasperreports.engine.JRGenericPrintElement;
import net.sf.jasperreports.engine.JRPrintImage;
import net.sf.jasperreports.engine.JRRuntimeException;
import net.sf.jasperreports.pdf.GenericElementPdfHandler;
import net.sf.jasperreports.pdf.JRPdfExporter;
import net.sf.jasperreports.pdf.JRPdfExporterContext;

/**
 * PDF export handler: the HTML is exported as an image.
 */
public class HtmlElementPdfHandler implements GenericElementPdfHandler
{
	private static final Log log = LogFactory.getLog(HtmlElementPdfHandler.class);

	private static final HtmlElementPdfHandler INSTANCE = new HtmlElementPdfHandler();

	public static HtmlElementPdfHandler getInstance()
	{
		return INSTANCE;
	}

	@Override
	public void exportElement(JRPdfExporterContext exporterContext, JRGenericPrintElement element)
	{
		try
		{
			JRPdfExporter exporter = (JRPdfExporter) exporterContext.getExporterRef();
			if (Boolean.TRUE.equals(element.getParameterValue(HtmlPrintElement.PARAMETER_PDF_VECTOR))
					&& exportVector(exporterContext, exporter, element))
			{
				return;
			}
			JRPrintImage image = HtmlPrintElementUtils.getHtmlPrintElement(exporterContext.getJasperReportsContext())
					.createImageFromElement(exporterContext.getJasperReportsContext(), element, false);
			exporter.exportImage(image);
		}
		catch (Exception e)
		{
			throw new JRRuntimeException(e);
		}
	}

	/**
	 * Exports the element as vector content: Chrome prints its part of the HTML document to a
	 * one-page PDF, which is placed on the page like a stamp. The text stays real text.
	 *
	 * @return false if Chrome is not available or fails (the element is then exported as an image)
	 */
	protected boolean exportVector(JRPdfExporterContext exporterContext, JRPdfExporter exporter,
			JRGenericPrintElement element) throws Exception
	{
		JasperReportsContext context = exporterContext.getJasperReportsContext();
		ChromeHtmlRenderer renderer = ChromeHtmlRenderer.getInstance(context);
		PdfWriter writer = exporterContext.getPdfWriter();
		if (renderer == null || writer == null || element.getWidth() <= 0 || element.getHeight() <= 0)
		{
			return false;
		}

		Object partValue = element.getParameterValue(HtmlPrintElement.PARAMETER_PART_Y);
		int partY = partValue instanceof Integer ? (Integer) partValue : 0;

		byte[] pdf;
		try
		{
			String content = (String) element.getParameterValue(HtmlPrintElement.PARAMETER_HTML_CONTENT);
			String url = (String) element.getParameterValue(HtmlPrintElement.PARAMETER_HTML_URL);
			String allowedSchemes = (String) element.getParameterValue(HtmlPrintElement.PARAMETER_ALLOWED_URL_SCHEMES);
			if (content == null && url != null)
			{
				content = HtmlUrlLoader.loadText(context, new URL(url), allowedSchemes);
			}
			Object external = element.getParameterValue(HtmlPrintElement.PARAMETER_EXTERNAL_RESOURCES);
			pdf = renderer.printPdf(content, url, element.getWidth(), partY, element.getHeight(),
					Boolean.TRUE.equals(element.getParameterValue(HtmlPrintElement.PARAMETER_ALLOW_JAVASCRIPT)),
					allowedSchemes, !(external instanceof Boolean) || (Boolean) external);
		}
		catch (Exception e)
		{
			if (log.isWarnEnabled())
			{
				log.warn("HTML component: Chrome could not print the content to PDF, using an image", e);
			}
			return false;
		}

		// background and border of the element, as for an image
		JRBasePrintImage box = new JRBasePrintImage(element.getDefaultStyleProvider());
		box.setX(element.getX());
		box.setY(element.getY());
		box.setWidth(element.getWidth());
		box.setHeight(element.getHeight());
		box.setStyle(element.getStyle());
		box.setMode(element.getMode());
		box.setBackcolor(element.getBackcolor());
		box.setForecolor(element.getForecolor());
		exporter.exportImage(box);

		PdfReader reader = new PdfReader(pdf);
		try
		{
			PdfImportedPage page = writer.getImportedPage(reader, 1);
			// the page is width x height CSS pixels (3/4 point): scale it to the element size
			float scaleX = element.getWidth() / page.getWidth();
			float scaleY = element.getHeight() / page.getHeight();
			float x = element.getX() + exporterContext.getOffsetX();
			float y = writer.getPageSize().getHeight() - (element.getY() + exporterContext.getOffsetY()) - element.getHeight();
			PdfContentByte content = writer.getDirectContent();
			content.saveState();
			// keep the content inside the element box
			content.rectangle(x, y, element.getWidth(), element.getHeight());
			content.clip();
			content.newPath();
			content.addTemplate(page, scaleX, 0, 0, scaleY, x, y);
			content.restoreState();
			writer.freeReader(reader);
		}
		finally
		{
			reader.close();
		}
		return true;
	}

	@Override
	public boolean toExport(JRGenericPrintElement element)
	{
		return true;
	}
}
