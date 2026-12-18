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

import java.io.Serializable;

import com.fasterxml.jackson.annotation.JsonGetter;
import com.fasterxml.jackson.annotation.JsonIgnore;
import com.fasterxml.jackson.annotation.JsonSetter;
import com.fasterxml.jackson.annotation.JsonTypeName;
import com.fasterxml.jackson.dataformat.xml.annotation.JacksonXmlProperty;

import net.sf.jasperreports.engine.JRCloneable;
import net.sf.jasperreports.engine.JRConstants;
import net.sf.jasperreports.engine.JREvaluation;
import net.sf.jasperreports.engine.JRExpression;
import net.sf.jasperreports.engine.JRRuntimeException;
import net.sf.jasperreports.engine.base.JRBaseObjectFactory;
import net.sf.jasperreports.engine.component.BaseComponentContext;
import net.sf.jasperreports.engine.component.ComponentContext;
import net.sf.jasperreports.engine.component.ContextAwareComponent;
import net.sf.jasperreports.engine.design.events.JRChangeEventsSupport;
import net.sf.jasperreports.engine.design.events.JRPropertyChangeSupport;
import net.sf.jasperreports.engine.type.EvaluationTimeEnum;
import net.sf.jasperreports.engine.type.HorizontalImageAlignEnum;
import net.sf.jasperreports.engine.type.ScaleImageEnum;
import net.sf.jasperreports.engine.type.VerticalImageAlignEnum;
import net.sf.jasperreports.engine.util.JRCloneUtils;

/**
 * HTML component for JasperReports 7.
 * <p>
 * Port of the JasperReports 6 HTML component ({@code hc:html}) to the JasperReports 7
 * Jackson based JRXML format. In JRXML it is written as:
 * <pre>
 * &lt;element kind="component" x="0" y="0" width="300" height="100"&gt;
 *   &lt;component kind="htmlcomponent" scaleType="RetainShape" hImageAlign="Left" vImageAlign="Middle"&gt;
 *     &lt;contentExpression&gt;&lt;![CDATA["&lt;p&gt;Hello&lt;/p&gt;"]]&gt;&lt;/contentExpression&gt;
 *   &lt;/component&gt;
 * &lt;/element&gt;
 * </pre>
 * The component kind {@value #COMPONENT_NAME} is the same as the one used by the
 * Jaspersoft Pro HTML component.
 */
@JsonTypeName(HtmlComponent.COMPONENT_NAME)
public class HtmlComponent implements ContextAwareComponent, JREvaluation, Serializable, JRChangeEventsSupport, JRCloneable
{
	private static final long serialVersionUID = JRConstants.SERIAL_VERSION_UID;

	/**
	 * The component kind used in JRXML ({@code <component kind="htmlcomponent">}).
	 */
	public static final String COMPONENT_NAME = "htmlcomponent";

	public static final String PROPERTY_CONTENT_EXPRESSION = "contentExpression";
	public static final String PROPERTY_SCALE_TYPE = "scaleType";
	public static final String PROPERTY_HORIZONTAL_IMAGE_ALIGN = "hImageAlign";
	public static final String PROPERTY_VERTICAL_IMAGE_ALIGN = "vImageAlign";
	public static final String PROPERTY_CLIP_ON_OVERFLOW = "clipOnOverflow";
	public static final String PROPERTY_EVALUATION_TIME = "evaluationTime";
	public static final String PROPERTY_EVALUATION_GROUP = "evaluationGroup";

	private JRExpression contentExpression;
	private ScaleImageEnum scaleType = ScaleImageEnum.RETAIN_SHAPE;
	private HorizontalImageAlignEnum horizontalImageAlign = HorizontalImageAlignEnum.LEFT;
	private VerticalImageAlignEnum verticalImageAlign = VerticalImageAlignEnum.MIDDLE;
	private EvaluationTimeEnum evaluationTime = EvaluationTimeEnum.NOW;
	private String evaluationGroup;
	private Boolean clipOnOverflow = Boolean.TRUE;

	private ComponentContext context;

	private transient JRPropertyChangeSupport eventSupport;

	public HtmlComponent()
	{
	}

	public HtmlComponent(HtmlComponent component, JRBaseObjectFactory objectFactory)
	{
		this.contentExpression = objectFactory.getExpression(component.getContentExpression());
		this.scaleType = component.getScaleType();
		this.horizontalImageAlign = component.getHorizontalImageAlign();
		this.verticalImageAlign = component.getVerticalImageAlign();
		this.evaluationTime = component.getEvaluationTime();
		this.evaluationGroup = component.getEvaluationGroup();
		this.clipOnOverflow = component.getClipOnOverflow();
		this.context = new BaseComponentContext(component.getContext(), objectFactory);
	}

	@Override
	public void setContext(ComponentContext context)
	{
		this.context = context;
	}

	@Override
	public ComponentContext getContext()
	{
		return context;
	}

	/**
	 * The expression that produces the HTML content (a String with HTML code).
	 */
	@JsonGetter(PROPERTY_CONTENT_EXPRESSION)
	public JRExpression getContentExpression()
	{
		return contentExpression;
	}

	@JsonSetter(PROPERTY_CONTENT_EXPRESSION)
	public void setContentExpression(JRExpression contentExpression)
	{
		Object old = this.contentExpression;
		this.contentExpression = contentExpression;
		getEventSupport().firePropertyChange(PROPERTY_CONTENT_EXPRESSION, old, this.contentExpression);
	}

	@JsonGetter(PROPERTY_SCALE_TYPE)
	@JacksonXmlProperty(localName = PROPERTY_SCALE_TYPE, isAttribute = true)
	public ScaleImageEnum getScaleType()
	{
		return scaleType;
	}

	@JsonSetter(PROPERTY_SCALE_TYPE)
	public void setScaleType(ScaleImageEnum scaleType)
	{
		Object old = this.scaleType;
		this.scaleType = scaleType;
		getEventSupport().firePropertyChange(PROPERTY_SCALE_TYPE, old, this.scaleType);
	}

	@JsonGetter(PROPERTY_HORIZONTAL_IMAGE_ALIGN)
	@JacksonXmlProperty(localName = PROPERTY_HORIZONTAL_IMAGE_ALIGN, isAttribute = true)
	public HorizontalImageAlignEnum getHorizontalImageAlign()
	{
		return horizontalImageAlign;
	}

	@JsonSetter(PROPERTY_HORIZONTAL_IMAGE_ALIGN)
	public void setHorizontalImageAlign(HorizontalImageAlignEnum horizontalImageAlign)
	{
		Object old = this.horizontalImageAlign;
		this.horizontalImageAlign = horizontalImageAlign;
		getEventSupport().firePropertyChange(PROPERTY_HORIZONTAL_IMAGE_ALIGN, old, this.horizontalImageAlign);
	}

	@JsonGetter(PROPERTY_VERTICAL_IMAGE_ALIGN)
	@JacksonXmlProperty(localName = PROPERTY_VERTICAL_IMAGE_ALIGN, isAttribute = true)
	public VerticalImageAlignEnum getVerticalImageAlign()
	{
		return verticalImageAlign;
	}

	@JsonSetter(PROPERTY_VERTICAL_IMAGE_ALIGN)
	public void setVerticalImageAlign(VerticalImageAlignEnum verticalImageAlign)
	{
		Object old = this.verticalImageAlign;
		this.verticalImageAlign = verticalImageAlign;
		getEventSupport().firePropertyChange(PROPERTY_VERTICAL_IMAGE_ALIGN, old, this.verticalImageAlign);
	}

	@Override
	@JsonGetter(PROPERTY_EVALUATION_TIME)
	@JacksonXmlProperty(localName = PROPERTY_EVALUATION_TIME, isAttribute = true)
	public EvaluationTimeEnum getEvaluationTime()
	{
		return evaluationTime;
	}

	@JsonSetter(PROPERTY_EVALUATION_TIME)
	public void setEvaluationTime(EvaluationTimeEnum evaluationTime)
	{
		Object old = this.evaluationTime;
		this.evaluationTime = evaluationTime;
		getEventSupport().firePropertyChange(PROPERTY_EVALUATION_TIME, old, this.evaluationTime);
	}

	@Override
	@JsonGetter(PROPERTY_EVALUATION_GROUP)
	@JacksonXmlProperty(localName = PROPERTY_EVALUATION_GROUP, isAttribute = true)
	public String getEvaluationGroup()
	{
		return evaluationGroup;
	}

	@JsonSetter(PROPERTY_EVALUATION_GROUP)
	public void setEvaluationGroup(String evaluationGroup)
	{
		Object old = this.evaluationGroup;
		this.evaluationGroup = evaluationGroup;
		getEventSupport().firePropertyChange(PROPERTY_EVALUATION_GROUP, old, this.evaluationGroup);
	}

	@JsonGetter(PROPERTY_CLIP_ON_OVERFLOW)
	@JacksonXmlProperty(localName = PROPERTY_CLIP_ON_OVERFLOW, isAttribute = true)
	public Boolean getClipOnOverflow()
	{
		return clipOnOverflow;
	}

	@JsonSetter(PROPERTY_CLIP_ON_OVERFLOW)
	public void setClipOnOverflow(Boolean clipOnOverflow)
	{
		Object old = this.clipOnOverflow;
		this.clipOnOverflow = clipOnOverflow;
		getEventSupport().firePropertyChange(PROPERTY_CLIP_ON_OVERFLOW, old, this.clipOnOverflow);
	}

	@Override
	@JsonIgnore
	public JRPropertyChangeSupport getEventSupport()
	{
		synchronized (this)
		{
			if (eventSupport == null)
			{
				eventSupport = new JRPropertyChangeSupport(this);
			}
		}
		return eventSupport;
	}

	@Override
	public Object clone()
	{
		HtmlComponent clone = null;
		try
		{
			clone = (HtmlComponent) super.clone();
		}
		catch (CloneNotSupportedException e)
		{
			// never
			throw new JRRuntimeException(e);
		}
		clone.contentExpression = JRCloneUtils.nullSafeClone(contentExpression);
		clone.eventSupport = null;
		return clone;
	}
}
