package tests.freemind;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertTrue;

import java.awt.image.BufferedImage;
import java.io.File;
import java.net.URL;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.ArrayList;
import java.util.List;
import java.util.Properties;

import javax.imageio.ImageIO;
import javax.swing.ImageIcon;

import freemind.main.FreeMind;
import freemind.main.Resources;
import freemind.view.ImageFactory;
import org.junit.Test;

/**
 * Verifies the pre-rendered PNG assets used instead of invoking Batik at
 * runtime. SVG files remain the editable source for these renditions.
 */
public class SvgIconRenderTest {

    private static final int[] PNG_SIZES = { 16, 32, 64, 128 };

    @Test
    public void testEverySvgHasVisiblePngRenditions() throws Exception {
        Path iconsDir = findImagesDirectory();
        List<Path> svgFiles = new ArrayList<>();
        try (java.util.stream.Stream<Path> paths = Files.walk(iconsDir)) {
            paths.filter(path -> path.getFileName().toString()
                    .toLowerCase(java.util.Locale.ENGLISH).endsWith(".svg"))
                    .forEach(svgFiles::add);
        }
        assertTrue("Must find SVG icons under " + iconsDir, !svgFiles.isEmpty());

        List<String> failures = new ArrayList<>();
        for (Path svg : svgFiles) {
            URL svgUrl = svg.toUri().toURL();
            ImageIcon loaded = ImageFactory.getInstance().createIcon(svgUrl);
            if (loaded == null || loaded.getIconWidth() <= 0 || loaded.getIconHeight() <= 0) {
                failures.add(svg.getFileName() + ": ImageFactory could not load a PNG rendition");
            }

            for (int size : PNG_SIZES) {
                Path png = svg.resolveSibling(svg.getFileName().toString()
                        .replaceFirst("(?i)\\.svg$", "_" + size + ".png"));
                if (!Files.isRegularFile(png)) {
                    failures.add(png.getFileName() + ": missing");
                    continue;
                }
                BufferedImage image = ImageIO.read(png.toFile());
                if (image == null) {
                    failures.add(png.getFileName() + ": unreadable");
                    continue;
                }
                if (image.getWidth() != size || image.getHeight() != size) {
                    failures.add(png.getFileName() + ": expected " + size + "x" + size
                            + ", got " + image.getWidth() + "x" + image.getHeight());
                }
                if (!hasVisiblePixels(image)) {
                    failures.add(png.getFileName() + ": fully transparent");
                }
            }
        }

        assertTrue("SVG PNG rendition failures:\n" + String.join("\n", failures), failures.isEmpty());
    }

    @Test
    public void testImageFactoryLoadsSvgWithoutBlankImage() throws Exception {
        Path iconsDir = findImagesDirectory();
        File[] toolbarSvgs = iconsDir.toFile().listFiles(
                (dir, name) -> name.toLowerCase(java.util.Locale.ENGLISH).endsWith(".svg"));
        assertNotNull("Toolbar SVG directory must exist", toolbarSvgs);
        assertTrue("Must find toolbar SVG icons", toolbarSvgs.length > 0);

        for (File svg : toolbarSvgs) {
            ImageIcon icon = ImageFactory.getInstance().createIcon(svg.toURI().toURL());
            assertNotNull(svg.getName(), icon);
            assertNotNull(svg.getName() + " must have an image", icon.getImage());
            assertTrue(svg.getName() + " must have positive width", icon.getIconWidth() > 0);
            assertTrue(svg.getName() + " must have positive height", icon.getIconHeight() > 0);

            BufferedImage painted = new BufferedImage(icon.getIconWidth(), icon.getIconHeight(),
                    BufferedImage.TYPE_INT_ARGB);
            java.awt.Graphics2D graphics = painted.createGraphics();
            try {
                icon.paintIcon(null, graphics, 0, 0);
            } finally {
                graphics.dispose();
            }
            assertTrue(svg.getName() + " rendered a blank image", hasVisiblePixels(painted));
        }
    }

    @Test
    public void testSvgPngRenditionTracksDpiScale() throws Exception {
        Path svg = findImagesDirectory().resolve("filenew.svg");
        Properties properties = Resources.getInstance().getProperties();
        String previousScale = properties.getProperty(FreeMind.SCALING_FACTOR_PROPERTY);
        try {
            properties.setProperty(FreeMind.SCALING_FACTOR_PROPERTY, "200");
            ImageIcon scaled = ImageFactory.getInstance().createIcon(svg.toUri().toURL());
            ImageIcon unscaled = ImageFactory.getInstance().createUnscaledIcon(svg.toUri().toURL());
            assertEquals("200% toolbar icon should use the 64 px rendition", 64,
                    scaled.getIconWidth());
            assertEquals("Map icons remain logical-size before map zoom/DPI scaling", 32,
                    unscaled.getIconWidth());
        } finally {
            if (previousScale == null) {
                properties.remove(FreeMind.SCALING_FACTOR_PROPERTY);
            } else {
                properties.setProperty(FreeMind.SCALING_FACTOR_PROPERTY, previousScale);
            }
        }
    }

    private boolean hasVisiblePixels(BufferedImage image) {
        if (!image.getColorModel().hasAlpha()) {
            return true;
        }
        for (int y = 0; y < image.getHeight(); y++) {
            for (int x = 0; x < image.getWidth(); x++) {
                if (image.getRGB(x, y) >>> 24 != 0) {
                    return true;
                }
            }
        }
        return false;
    }

    private Path findImagesDirectory() {
        Path moduleRelative = Paths.get("..", "images");
        if (Files.isDirectory(moduleRelative)) {
            return moduleRelative.normalize();
        }
        Path projectRelative = Paths.get("images");
        assertTrue("images directory must exist", Files.isDirectory(projectRelative));
        return projectRelative.normalize();
    }
}
