/*
 * FreeMind - A Program for creating and viewing MindmapsCopyright (C) 2000-2015
 * Christian Foltin, Joerg Mueller, Daniel Polansky, Dimitri Polivaev and
 * others.
 *
 * See COPYING for Details
 *
 * This program is free software; you can redistribute it and/or
 * modify it under the terms of the GNU General Public License
 * as published by the Free Software Foundation; either version 2
 * of the License, or (at your option) any later version.
 *
 * This program is distributed in the hope that it will be useful,
 * but WITHOUT ANY WARRANTY; without even the implied warranty of
 * MERCHANTABILITY or FITNESS FOR A PARTICULAR PURPOSE.  See the
 * GNU General Public License for more details.
 *
 * You should have received a copy of the GNU General Public License
 * along with this program; if not, write to the Free Software
 * Foundation, Inc., 59 Temple Place - Suite 330, Boston, MA  02111-1307, USA.
 */

package freemind.view;

import java.awt.Graphics2D;
import java.awt.Image;
import java.awt.RenderingHints;
import java.awt.image.BufferedImage;
import java.net.URL;
import java.net.URLConnection;
import java.util.Locale;

import javax.imageio.ImageIO;
import javax.swing.ImageIcon;

import freemind.main.FreeMind;
import freemind.main.Resources;
import freemind.main.Tools;

/**
 * @author foltin
 * @date 24.05.2015
 */
public class ImageFactory {
	/** PNG renditions generated from the SVG sources by tools/render-svg-icons.sh. */
	private static final int[] SVG_PNG_SIZES = { 16, 32, 64, 128 };

	private static ImageFactory mInstance = null;

	public static ImageFactory getInstance() {
		if (mInstance == null) {
			mInstance = new ImageFactory();
		}
		return mInstance;
	}

	private int getConfiguredIconSize() {
		return Math.max(1, Resources.getInstance().getIntProperty(
				FreeMind.RESOURCES_TOOLBAR_ICON_SIZE, 32));
	}

	private ImageIcon scaleToConfiguredSize(ImageIcon icon) {
		if (icon == null) {
			return null;
		}
		int targetSize = getConfiguredIconSize();
		if (icon.getIconWidth() != targetSize || icon.getIconHeight() != targetSize) {
			BufferedImage source = toBufferedImage(icon.getImage());
			if (source != null) {
				icon.setImage(scaleBufferedImage(source, targetSize, targetSize));
			}
		}
		return icon;
	}

	public ImageIcon createIcon(URL pUrl) {
		if (pUrl == null) {
			return null;
		}
		if (isSvg(pUrl)) {
			return createSvgPngIcon(pUrl, true);
		}
		boolean isToolbarOrBubbleIcon = isToolbarOrBubbleIcon(pUrl);
		if (Tools.getScalingFactorPlain() == 100) {
			ImageIcon icon = createUnscaledIcon(pUrl);
			if (isToolbarOrBubbleIcon) {
				scaleToConfiguredSize(icon);
			}
			return icon;
		}
		ScalableImageIcon icon = new ScalableImageIcon(pUrl);
		if (isToolbarOrBubbleIcon) {
			scaleToConfiguredSize(icon);
		}
		icon.setScale(Tools.getScalingFactor());
		return icon;
	}

	/**
	 * SVGs are never parsed or rendered at runtime. Load the smallest generated
	 * PNG rendition that is at least the requested size, then scale synchronously
	 * only when the exact size is not available.
	 */
	private ImageIcon createSvgPngIcon(URL svgUrl, boolean applyDpiScale) {
		int targetSize = getConfiguredIconSize();
		if (applyDpiScale) {
			targetSize = Math.max(1, Math.round(targetSize * Tools.getScalingFactor()));
		}

		BufferedImage image = readSvgPngRendition(svgUrl, targetSize);
		if (image == null) {
			image = readPng(siblingUrl(svgUrl, ".png"));
		}
		if (image == null) {
			image = readPng(fallbackIconUrl(svgUrl));
		}
		if (image == null) {
			image = readPng(Resources.getInstance().getResource("images/IconNotFound.png"));
		}
		if (image == null) {
			Resources.getInstance().getLogger(ImageFactory.class.getName()).warning(
					"No PNG rendition found for SVG icon: " + svgUrl);
			return null;
		}
		return new ImageIcon(scaleBufferedImage(image, targetSize, targetSize));
	}

	private BufferedImage readSvgPngRendition(URL svgUrl, int targetSize) {
		int selectedSize = SVG_PNG_SIZES[SVG_PNG_SIZES.length - 1];
		for (int size : SVG_PNG_SIZES) {
			if (size >= targetSize) {
				selectedSize = size;
				break;
			}
		}
		return readPng(sizedSiblingUrl(svgUrl, selectedSize));
	}

	private URL sizedSiblingUrl(URL svgUrl, int size) {
		return replaceSvgExtension(svgUrl, "_" + size + ".png");
	}

	private URL siblingUrl(URL svgUrl, String extension) {
		return replaceSvgExtension(svgUrl, extension);
	}

	private URL fallbackIconUrl(URL svgUrl) {
		String external = svgUrl.toExternalForm();
		if (!external.contains("/icons/")) {
			return null;
		}
		try {
			return new URL(external.replace("/icons/", "/icons/fallback/")
					.replaceFirst("(?i)\\.svg(?=([?#]|$))", ".png"));
		} catch (Exception e) {
			return null;
		}
	}

	private URL replaceSvgExtension(URL svgUrl, String extension) {
		try {
			return new URL(svgUrl.toExternalForm().replaceFirst(
					"(?i)\\.svg(?=([?#]|$))", extension));
		} catch (Exception e) {
			return null;
		}
	}

	private BufferedImage readPng(URL url) {
		if (url == null) {
			return null;
		}
		try {
			return ImageIO.read(url);
		} catch (Exception e) {
			return null;
		}
	}

	private BufferedImage scaleBufferedImage(BufferedImage source, int width, int height) {
		if (source.getWidth() == width && source.getHeight() == height) {
			return source;
		}
		BufferedImage scaled = new BufferedImage(width, height, BufferedImage.TYPE_INT_ARGB);
		Graphics2D g = scaled.createGraphics();
		try {
			g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
			g.setRenderingHint(RenderingHints.KEY_INTERPOLATION,
					RenderingHints.VALUE_INTERPOLATION_BILINEAR);
			g.setRenderingHint(RenderingHints.KEY_RENDERING, RenderingHints.VALUE_RENDER_QUALITY);
			g.drawImage(source, 0, 0, width, height, null);
		} finally {
			g.dispose();
		}
		return scaled;
	}

	private BufferedImage toBufferedImage(Image image) {
		if (image == null) {
			return null;
		}
		if (image instanceof BufferedImage) {
			return (BufferedImage) image;
		}
		int width = image.getWidth(null);
		int height = image.getHeight(null);
		if (width <= 0 || height <= 0) {
			return null;
		}
		BufferedImage buffered = new BufferedImage(width, height, BufferedImage.TYPE_INT_ARGB);
		Graphics2D g = buffered.createGraphics();
		try {
			g.drawImage(image, 0, 0, null);
		} finally {
			g.dispose();
		}
		return buffered;
	}

	private boolean isSvg(URL url) {
		return url.getPath().toLowerCase(Locale.ENGLISH).endsWith(".svg");
	}

	private boolean isToolbarOrBubbleIcon(URL url) {
		String path = url.getPath().toLowerCase(Locale.ENGLISH);
		return path.contains("images/icons/") || path.contains("/icons/");
	}

	/**
	 * All icons directly displayed in the mindmap view are scaled by the zoom.
	 */
	public ImageIcon createUnscaledIcon(URL pResource) {
		if (pResource == null) {
			return null;
		}
		if (isSvg(pResource)) {
			return createSvgPngIcon(pResource, false);
		}
		ImageIcon icon = new ImageIcon(pResource);
		if (isToolbarOrBubbleIcon(pResource)) {
			scaleToConfiguredSize(icon);
		}
		return icon;
	}

	/**
	 * @param pString
	 * @return
	 */
	public ImageIcon createIcon(String pFilePath) {
		int scaleFactor = Tools.getScalingFactorPlain();
		if (scaleFactor != 100 && pFilePath.toLowerCase(Locale.ENGLISH).endsWith(".png")) {
			// Try to find a scaled variant (e.g., icon_32.png for 200%).
			String scaledSuffix = "_" + (scaleFactor / 100 * 16) + ".png";
			try {
				URL url = Resources.getInstance().getResource(
						pFilePath.replaceFirst("(?i)\\.png$", scaledSuffix));
				if (url != null) {
					URLConnection connection = url.openConnection();
					if (connection.getContentLength() > 0) {
						return createUnscaledIcon(url);
					}
				}
			} catch (Exception e) {
				// Fall through to the regular icon.
			}
		}
		return createIcon(Resources.getInstance().getResource(pFilePath));
	}
}
