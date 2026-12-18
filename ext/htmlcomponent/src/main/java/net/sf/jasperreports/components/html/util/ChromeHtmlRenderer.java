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

import java.awt.image.BufferedImage;
import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.security.SecureRandom;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.concurrent.Semaphore;
import java.util.concurrent.TimeUnit;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Stream;

import javax.imageio.ImageIO;

import org.apache.commons.logging.Log;
import org.apache.commons.logging.LogFactory;

import net.sf.jasperreports.components.html.HtmlComponentProperties;
import net.sf.jasperreports.engine.JRPropertiesUtil;
import net.sf.jasperreports.engine.JRRuntimeException;
import net.sf.jasperreports.engine.JasperReportsContext;

/**
 * Renders HTML with Chrome/Chromium in headless mode, started from the command line
 * (no DevTools client library needed, works with current Chrome versions).
 * <p>
 * Two operations are provided: {@link #measure measuring} a document (height and position of the
 * text lines, used to split the content over several pages without cutting lines) and taking a
 * {@link #screenshot screenshot} of a part of it.
 * <p>
 * Security: every document gets a Content-Security-Policy: page scripts and event handlers
 * are blocked unless JavaScript is allowed, network requests (fetch, XHR, websockets) are
 * blocked, and resources are only loaded from the allowed URL schemes (default http, https;
 * never local files). Each run uses a new temporary profile, has a timeout and the number
 * of concurrent Chrome processes is limited.
 */
public final class ChromeHtmlRenderer
{
	private static final Log log = LogFactory.getLog(ChromeHtmlRenderer.class);

	private static final Pattern RESULT_PATTERN = Pattern.compile("data-jr-result=\"([^\"]*)\"");
	private static final SecureRandom RANDOM = new SecureRandom();
	private static final int CACHE_SIZE = 64;
	/**
	 * Minimum window height of a screenshot: with some small window heights (about 100-200 px),
	 * Chrome headless takes the screenshot before the page is fully drawn. The screenshot is taken
	 * with a taller window and cropped to the requested height.
	 */
	private static final int MIN_SCREENSHOT_WINDOW_HEIGHT = 400;

	private static final Map<String, ChromeHtmlRenderer> INSTANCES = new LinkedHashMap<>();
	private static final Pattern SCRIPT_PATTERN = Pattern.compile("<script\\b.*?</script\\s*>",
			Pattern.CASE_INSENSITIVE | Pattern.DOTALL);
	private static final Map<String, String> DOM_CACHE = Collections.synchronizedMap(
		new LinkedHashMap<String, String>(16, 0.75f, true)
		{
			private static final long serialVersionUID = 1L;

			@Override
			protected boolean removeEldestEntry(Map.Entry<String, String> eldest)
			{
				return size() > CACHE_SIZE;
			}
		});
	private static final Map<String, byte[]> SCREENSHOT_CACHE = Collections.synchronizedMap(
		new LinkedHashMap<String, byte[]>(16, 0.75f, true)
		{
			private static final long serialVersionUID = 1L;

			@Override
			protected boolean removeEldestEntry(Map.Entry<String, byte[]> eldest)
			{
				return size() > CACHE_SIZE;
			}
		});

	/**
	 * Script that measures the document once it is loaded (and its fonts are ready) and writes
	 * the result into the {@code data-jr-result} attribute of the root element:
	 * {@code height|top,bottom;top,bottom;...} for every text line and replaced element.
	 */
	private static final String MEASURE_SCRIPT =
		"(function(){"
		+ "function run(){"
		+ "var de=document.documentElement,b=document.body||de;"
		+ "var bs=getComputedStyle(b),h=b.getBoundingClientRect().bottom+(parseFloat(bs.marginBottom)||0)+(parseFloat(getComputedStyle(de).paddingBottom)||0);"
		+ "var all=b.getElementsByTagName('*');for(var k=0;k<all.length;k++){var rb=all[k].getBoundingClientRect();if(rb.height>0&&rb.bottom>h)h=rb.bottom;}"
		+ "h=Math.ceil(h+window.scrollY);"
		+ "var out=[],r=document.createRange(),w=document.createTreeWalker(b,NodeFilter.SHOW_TEXT,null),n,i,q;"
		+ "while((n=w.nextNode())){if(!/\\S/.test(n.nodeValue))continue;r.selectNodeContents(n);var rs=r.getClientRects();"
		+ "for(i=0;i<rs.length;i++){q=rs[i];if(q.height>0)out.push(Math.floor(q.top+window.scrollY)+','+Math.ceil(q.bottom+window.scrollY));}}"
		+ "var els=b.querySelectorAll('img,svg,canvas,video,iframe,object,embed,input,button,select,textarea,hr,tr');"
		+ "for(i=0;i<els.length;i++){q=els[i].getBoundingClientRect();if(q.height>0&&(els[i].tagName!=='TR'||q.height<200))"
		+ "out.push(Math.floor(q.top+window.scrollY)+','+Math.ceil(q.bottom+window.scrollY));}"
		+ "de.setAttribute('data-jr-result',h+'|'+out.join(';'));}"
		+ "function go(){(document.fonts&&document.fonts.ready?document.fonts.ready:Promise.resolve()).then(run,run);}"
		+ "if(document.readyState==='complete')go();else window.addEventListener('load',go);"
		+ "})();";

	private final Path executable;
	private final boolean noSandbox;
	private final long timeout;
	private final Semaphore processes;

	private ChromeHtmlRenderer(Path executable, boolean noSandbox, long timeout, int maxProcesses)
	{
		this.executable = executable;
		this.noSandbox = noSandbox;
		this.timeout = timeout;
		this.processes = new Semaphore(Math.max(1, maxProcesses), true);
	}

	/**
	 * Returns the Chrome renderer configured in the context, or null if Chrome is not available.
	 */
	public static ChromeHtmlRenderer getInstance(JasperReportsContext jasperReportsContext)
	{
		JRPropertiesUtil properties = JRPropertiesUtil.getInstance(HtmlPrintElement.context(jasperReportsContext));
		String path = properties.getProperty(HtmlComponentProperties.PROPERTY_CHROME_PATH);
		if (path == null || path.trim().isEmpty())
		{
			path = properties.getProperty("net.sf.jasperreports.chrome.executable.path");
		}
		Path executable = path == null || path.trim().isEmpty() ? findChromeExecutable() : Paths.get(path.trim());
		if (executable == null || !Files.isRegularFile(executable))
		{
			return null;
		}
		boolean noSandbox = properties.getBooleanProperty(HtmlComponentProperties.PROPERTY_CHROME_NO_SANDBOX, false);
		long timeout = properties.getLongProperty(HtmlComponentProperties.PROPERTY_CHROME_TIMEOUT,
				HtmlComponentProperties.DEFAULT_CHROME_TIMEOUT);
		int maxProcesses = properties.getIntegerProperty(HtmlComponentProperties.PROPERTY_CHROME_MAX_PROCESSES,
				HtmlComponentProperties.DEFAULT_CHROME_MAX_PROCESSES);

		String key = executable + "|" + noSandbox + "|" + timeout + "|" + maxProcesses;
		synchronized (INSTANCES)
		{
			ChromeHtmlRenderer renderer = INSTANCES.get(key);
			if (renderer == null)
			{
				renderer = new ChromeHtmlRenderer(executable, noSandbox, timeout, maxProcesses);
				INSTANCES.put(key, renderer);
				if (log.isInfoEnabled())
				{
					log.info("HTML component: using Chrome headless renderer " + executable);
				}
			}
			return renderer;
		}
	}

	/**
	 * Searches Chrome/Chromium in the usual installation paths (Windows, Linux, macOS).
	 */
	public static Path findChromeExecutable()
	{
		List<String> candidates = new ArrayList<>();
		String os = System.getProperty("os.name", "").toLowerCase(Locale.ROOT);
		if (os.contains("win"))
		{
			for (String env : new String[] {"ProgramFiles", "ProgramFiles(x86)", "LOCALAPPDATA"})
			{
				String dir = System.getenv(env);
				if (dir != null)
				{
					candidates.add(dir + "\\Google\\Chrome\\Application\\chrome.exe");
					candidates.add(dir + "\\Chromium\\Application\\chrome.exe");
					candidates.add(dir + "\\Microsoft\\Edge\\Application\\msedge.exe");
				}
			}
		}
		else if (os.contains("mac"))
		{
			candidates.add("/Applications/Google Chrome.app/Contents/MacOS/Google Chrome");
			candidates.add("/Applications/Chromium.app/Contents/MacOS/Chromium");
		}
		else
		{
			candidates.add("/usr/bin/google-chrome");
			candidates.add("/usr/bin/google-chrome-stable");
			candidates.add("/usr/bin/chromium");
			candidates.add("/usr/bin/chromium-browser");
			candidates.add("/snap/bin/chromium");
		}
		for (String candidate : candidates)
		{
			Path path = Paths.get(candidate);
			if (Files.isRegularFile(path))
			{
				return path;
			}
		}
		return null;
	}

	/**
	 * Builds the Content-Security-Policy of a rendered document.
	 *
	 * @param nonce nonce of the measurement script, or null
	 */
	public static String contentSecurityPolicy(boolean allowJavascript, String allowedSchemes,
			boolean externalResources, String nonce)
	{
		StringBuilder schemes = new StringBuilder();
		String list = allowedSchemes == null ? HtmlComponentProperties.DEFAULT_ALLOWED_URL_SCHEMES : allowedSchemes;
		for (String scheme : list.split(","))
		{
			String s = scheme.trim().toLowerCase(Locale.ROOT);
			if (!s.isEmpty() && s.matches("[a-z][a-z0-9+.-]*") && !"file".equals(s))
			{
				schemes.append(' ').append(s).append(':');
			}
		}
		String resources = (externalResources ? schemes.toString() : "") + " data:";
		String scripts = allowJavascript
				? "'unsafe-inline' 'unsafe-eval'" + (externalResources ? schemes.toString() : "")
				: (nonce == null ? "'none'" : "'nonce-" + nonce + "'");
		return "default-src 'none'; img-src" + resources + "; style-src 'unsafe-inline'" + resources
				+ "; font-src" + resources + "; media-src" + resources + "; script-src " + scripts
				+ "; connect-src 'none'; frame-src 'none'; child-src 'none'; worker-src 'none'"
				+ "; object-src 'none'; form-action 'none'; base-uri" + (schemes.length() == 0 ? " 'none'" : schemes.toString());
	}

	/**
	 * Measures a document rendered with the given width.
	 */
	public Measurement measure(String content, boolean legacy, String baseUrl, int width,
			boolean allowJavascript, String allowedSchemes, boolean externalResources)
	{
		String nonce = newNonce();
		String csp = contentSecurityPolicy(allowJavascript, allowedSchemes, externalResources, nonce);
		String headExtra = "<meta http-equiv=\"Content-Security-Policy\" content=\""
				+ HtmlDocumentBuilder.escapeAttribute(csp) + "\">"
				+ "<script nonce=\"" + nonce + "\">" + MEASURE_SCRIPT + "</script>";
		String document = HtmlDocumentBuilder.build(content, legacy, null, baseUrl, headExtra);

		String dom = run(document, width, 1000, 1, true);
		Matcher matcher = dom == null ? null : RESULT_PATTERN.matcher(dom);
		if (matcher == null || !matcher.find())
		{
			throw new JRRuntimeException("Chrome did not return the measurement of the HTML content");
		}
		return Measurement.parse(matcher.group(1));
	}

	/**
	 * Renders a document with Chrome and returns the resulting HTML (the DOM after the page has been
	 * loaded and, if allowed, its JavaScript has run). The scripts are removed from the result: they
	 * have already run, and running them again in the browser would change the content twice.
	 * <p>
	 * Used for the HTML export of content loaded from a URL, so that the browser receives the
	 * rendered content instead of a link to the site (many sites refuse to be shown in a frame).
	 */
	public String renderDom(String content, String baseUrl, int width,
			boolean allowJavascript, String allowedSchemes, boolean externalResources)
	{
		String csp = contentSecurityPolicy(allowJavascript, allowedSchemes, externalResources, null);
		String headExtra = "<meta http-equiv=\"Content-Security-Policy\" content=\""
				+ HtmlDocumentBuilder.escapeAttribute(csp) + "\">";
		String document = HtmlDocumentBuilder.build(content, false, null, baseUrl, headExtra);

		String key = cacheKey(document, width, 0, 0);
		String cached = DOM_CACHE.get(key);
		if (cached != null)
		{
			return cached;
		}
		String dom = run(document, width, 1000, 1, true);
		if (dom == null || dom.trim().isEmpty())
		{
			throw new JRRuntimeException("Chrome did not return the rendered HTML content");
		}
		dom = SCRIPT_PATTERN.matcher(dom).replaceAll("");
		DOM_CACHE.put(key, dom);
		return dom;
	}

	/**
	 * Takes a screenshot (PNG) of the part of the document that starts at {@code offsetY}.
	 *
	 * @param scale device scale factor (DPI / 72)
	 */
	public byte[] screenshot(String content, boolean legacy, String baseUrl, int width, int offsetY, int height,
			double scale, boolean allowJavascript, String allowedSchemes, boolean externalResources)
	{
		String csp = contentSecurityPolicy(allowJavascript, allowedSchemes, externalResources, null);
		String headExtra = "<meta http-equiv=\"Content-Security-Policy\" content=\""
				+ HtmlDocumentBuilder.escapeAttribute(csp) + "\">";
		String document = HtmlDocumentBuilder.build(content, legacy, offsetY, baseUrl, headExtra);

		String key = cacheKey(document, width, height, scale);
		byte[] cached = SCREENSHOT_CACHE.get(key);
		if (cached != null)
		{
			return cached;
		}
		byte[] png = runScreenshot(document, width, height, scale);
		SCREENSHOT_CACHE.put(key, png);
		return png;
	}

	/**
	 * Prints the part of the document that starts at {@code offsetY} to a PDF with a single page of
	 * {@code width} x {@code height} CSS pixels: vector graphics with real, selectable text.
	 * Background colors and images are kept.
	 * <p>
	 * The root element is cut to the height of the part ({@code contain: paint}), so that Chrome does
	 * not paginate the content itself (it would move lines to the next page and the part would not
	 * match the measured break) and the PDF only contains the text of this part.
	 */
	public byte[] printPdf(String content, String baseUrl, int width, int offsetY, int height,
			boolean allowJavascript, String allowedSchemes, boolean externalResources)
	{
		String csp = contentSecurityPolicy(allowJavascript, allowedSchemes, externalResources, null);
		String headExtra = "<meta http-equiv=\"Content-Security-Policy\" content=\""
				+ HtmlDocumentBuilder.escapeAttribute(csp) + "\">"
				+ "<style>@page{size:" + Math.max(1, width) + "px " + Math.max(1, height) + "px;margin:0;}"
				+ "html{-webkit-print-color-adjust:exact;print-color-adjust:exact;"
				+ "height:" + Math.max(1, height) + "px!important;overflow:hidden!important;contain:paint!important;}"
				+ "body{position:relative!important;top:" + (-Math.max(0, offsetY)) + "px!important;}</style>";
		String document = HtmlDocumentBuilder.build(content, false, null, baseUrl, headExtra);

		String key = "pdf|" + cacheKey(document, width, height, 0);
		byte[] cached = SCREENSHOT_CACHE.get(key);
		if (cached != null)
		{
			return cached;
		}
		Path dir = null;
		try
		{
			dir = Files.createTempDirectory("jr-htmlcomponent-");
			Path page = dir.resolve("page.html");
			Files.write(page, document.getBytes(StandardCharsets.UTF_8));
			Path pdf = dir.resolve("print.pdf");
			List<String> command = baseCommand(dir, width, Math.max(height, MIN_SCREENSHOT_WINDOW_HEIGHT), 1);
			command.add("--no-pdf-header-footer");
			command.add("--print-to-pdf-no-header");
			command.add("--print-to-pdf=" + pdf.toAbsolutePath());
			command.add(page.toUri().toString());
			execute(command, dir);
			if (!Files.isRegularFile(pdf) || Files.size(pdf) == 0)
			{
				throw new JRRuntimeException("Chrome did not produce the PDF of the HTML content");
			}
			byte[] bytes = Files.readAllBytes(pdf);
			SCREENSHOT_CACHE.put(key, bytes);
			return bytes;
		}
		catch (IOException e)
		{
			throw new JRRuntimeException(e);
		}
		finally
		{
			deleteRecursively(dir);
		}
	}

	private byte[] runScreenshot(String document, int width, int height, double scale)
	{
		Path dir = null;
		try
		{
			dir = Files.createTempDirectory("jr-htmlcomponent-");
			Path page = dir.resolve("page.html");
			Files.write(page, document.getBytes(StandardCharsets.UTF_8));
			Path png = dir.resolve("shot.png");
			List<String> command = baseCommand(dir, width, Math.max(height, MIN_SCREENSHOT_WINDOW_HEIGHT), scale);
			command.add("--screenshot=" + png.toAbsolutePath());
			command.add(page.toUri().toString());
			execute(command, dir);
			if (!Files.isRegularFile(png))
			{
				throw new JRRuntimeException("Chrome did not produce the screenshot of the HTML content");
			}
			return crop(Files.readAllBytes(png), (int) Math.round(height * scale));
		}
		catch (IOException e)
		{
			throw new JRRuntimeException(e);
		}
		finally
		{
			deleteRecursively(dir);
		}
	}

	private String run(String document, int width, int height, double scale, boolean dumpDom)
	{
		Path dir = null;
		try
		{
			dir = Files.createTempDirectory("jr-htmlcomponent-");
			Path page = dir.resolve("page.html");
			Files.write(page, document.getBytes(StandardCharsets.UTF_8));
			Path out = dir.resolve("dom.html");
			List<String> command = baseCommand(dir, width, height, scale);
			command.add("--dump-dom");
			command.add(page.toUri().toString());
			execute(command, dir, out.toFile());
			return new String(Files.readAllBytes(out), StandardCharsets.UTF_8);
		}
		catch (IOException e)
		{
			throw new JRRuntimeException(e);
		}
		finally
		{
			deleteRecursively(dir);
		}
	}

	private List<String> baseCommand(Path dir, int width, int height, double scale)
	{
		List<String> command = new ArrayList<>();
		command.add(executable.toString());
		command.add("--headless");
		if (noSandbox)
		{
			command.add("--no-sandbox");
		}
		command.add("--disable-gpu");
		command.add("--no-first-run");
		command.add("--no-default-browser-check");
		command.add("--disable-extensions");
		command.add("--disable-sync");
		command.add("--disable-background-networking");
		command.add("--disable-component-update");
		command.add("--disable-default-apps");
		command.add("--mute-audio");
		command.add("--hide-scrollbars");
		command.add("--user-data-dir=" + dir.resolve("profile").toAbsolutePath());
		command.add("--window-size=" + Math.max(1, width) + "," + Math.max(1, height));
		command.add("--force-device-scale-factor=" + String.format(Locale.ROOT, "%.4f", scale));
		command.add("--virtual-time-budget=5000");
		return command;
	}

	private void execute(List<String> command, Path dir) throws IOException
	{
		execute(command, dir, dir.resolve("out.log").toFile());
	}

	private void execute(List<String> command, Path dir, File stdout) throws IOException
	{
		boolean acquired = false;
		Process process = null;
		try
		{
			acquired = processes.tryAcquire(timeout, TimeUnit.MILLISECONDS);
			if (!acquired)
			{
				throw new JRRuntimeException("Timeout while waiting for a free Chrome process");
			}
			ProcessBuilder builder = new ProcessBuilder(command);
			builder.directory(dir.toFile());
			builder.redirectOutput(stdout);
			builder.redirectError(dir.resolve("err.log").toFile());
			process = builder.start();
			if (!process.waitFor(timeout, TimeUnit.MILLISECONDS))
			{
				throw new JRRuntimeException("Chrome did not finish rendering the HTML content within " + timeout + " ms");
			}
		}
		catch (InterruptedException e)
		{
			Thread.currentThread().interrupt();
			throw new JRRuntimeException(e);
		}
		finally
		{
			if (process != null && process.isAlive())
			{
				process.destroyForcibly();
			}
			if (acquired)
			{
				processes.release();
			}
		}
	}

	/**
	 * Crops a PNG image to the given height (in pixels).
	 */
	private static byte[] crop(byte[] png, int height) throws IOException
	{
		BufferedImage image = ImageIO.read(new ByteArrayInputStream(png));
		if (image == null || height <= 0 || image.getHeight() <= height)
		{
			return png;
		}
		BufferedImage cropped = image.getSubimage(0, 0, image.getWidth(), height);
		ByteArrayOutputStream out = new ByteArrayOutputStream();
		ImageIO.write(cropped, "png", out);
		return out.toByteArray();
	}

	private static String newNonce()
	{
		byte[] bytes = new byte[16];
		RANDOM.nextBytes(bytes);
		StringBuilder nonce = new StringBuilder();
		for (byte b : bytes)
		{
			nonce.append(String.format("%02x", b));
		}
		return nonce.toString();
	}

	private static String cacheKey(String document, int width, int height, double scale)
	{
		try
		{
			MessageDigest digest = MessageDigest.getInstance("SHA-256");
			digest.update(document.getBytes(StandardCharsets.UTF_8));
			StringBuilder key = new StringBuilder();
			for (byte b : digest.digest())
			{
				key.append(String.format("%02x", b));
			}
			return key.append('|').append(width).append('|').append(height).append('|').append(scale).toString();
		}
		catch (NoSuchAlgorithmException e)
		{
			throw new JRRuntimeException(e);
		}
	}

	private static void deleteRecursively(Path dir)
	{
		if (dir == null)
		{
			return;
		}
		try (Stream<Path> paths = Files.walk(dir))
		{
			paths.sorted(Comparator.reverseOrder()).forEach(path -> path.toFile().delete());
		}
		catch (IOException e)
		{
			if (log.isDebugEnabled())
			{
				log.debug("Failed to delete temporary folder " + dir, e);
			}
		}
	}

	/**
	 * Result of the measurement of a document: its height and the vertical extents of the
	 * text lines and replaced elements (positions where the content must not be cut).
	 */
	public static class Measurement
	{
		/** Pixels that the letters may be drawn below their line box. */
		private static final int INK_OVERFLOW = 2;

		private final int height;
		private final int[] tops;
		private final int[] bottoms;

		public Measurement(int height, int[] tops, int[] bottoms)
		{
			this.height = height;
			this.tops = tops;
			this.bottoms = bottoms;
		}

		static Measurement parse(String value)
		{
			String[] parts = value.split("\\|", 2);
			int height = Integer.parseInt(parts[0].trim());
			List<int[]> boxes = new ArrayList<>();
			if (parts.length > 1 && !parts[1].isEmpty())
			{
				for (String box : parts[1].split(";"))
				{
					String[] tb = box.split(",");
					if (tb.length == 2)
					{
						boxes.add(new int[] {Integer.parseInt(tb[0].trim()), Integer.parseInt(tb[1].trim())});
					}
				}
			}
			int[] tops = new int[boxes.size()];
			int[] bottoms = new int[boxes.size()];
			for (int i = 0; i < boxes.size(); i++)
			{
				tops[i] = boxes.get(i)[0];
				bottoms[i] = boxes.get(i)[1];
			}
			return new Measurement(height, tops, bottoms);
		}

		public int getHeight()
		{
			return height;
		}

		/**
		 * Returns the largest position in {@code (start, limit]} where the content can be cut
		 * without cutting a text line or an image, or -1 if there is none.
		 */
		public int findBreak(int start, int limit)
		{
			List<Integer> candidates = new ArrayList<>();
			candidates.add(limit);
			for (int i = 0; i < tops.length; i++)
			{
				if (tops[i] > start && tops[i] <= limit)
				{
					candidates.add(tops[i]);
				}
				if (bottoms[i] > start && bottoms[i] <= limit)
				{
					candidates.add(bottoms[i]);
				}
				// just below a line: the descenders of letters like p or g are drawn up to about
				// 2 pixels below the line box, in the empty space above the letters of the next line
				int belowLine = bottoms[i] + INK_OVERFLOW;
				if (belowLine > start && belowLine <= limit)
				{
					candidates.add(belowLine);
				}
			}
			Collections.sort(candidates, Collections.reverseOrder());
			for (int candidate : candidates)
			{
				if (isSafe(candidate))
				{
					return candidate;
				}
			}
			return -1;
		}

		/**
		 * A position is safe if it does not cut through a line or an image. A cut in the first pixels
		 * of a line is accepted: it is the empty space above the letters (the tops are also rounded
		 * down). A cut above the bottom of a line is not: it would cut the letters.
		 */
		private boolean isSafe(int y)
		{
			for (int i = 0; i < tops.length; i++)
			{
				if (tops[i] + INK_OVERFLOW + 1 < y && y < bottoms[i])
				{
					return false;
				}
			}
			return true;
		}
	}
}
