package sgdk.rescomp.extension;

import java.io.File;
import java.io.FileWriter;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Paths;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import javax.xml.parsers.DocumentBuilder;
import javax.xml.parsers.DocumentBuilderFactory;
import javax.xml.transform.Transformer;
import javax.xml.transform.TransformerFactory;
import javax.xml.transform.dom.DOMSource;
import javax.xml.transform.stream.StreamResult;
import org.w3c.dom.Document;
import org.w3c.dom.Element;
import org.w3c.dom.Node;
import org.w3c.dom.NodeList;
import org.w3c.dom.Text;
import sgdk.rescomp.Compiler;
import sgdk.rescomp.Processor;
import sgdk.rescomp.Resource;
import sgdk.rescomp.resource.Map;
import sgdk.rescomp.resource.Palette;
import sgdk.rescomp.resource.Tileset;
import sgdk.rescomp.tool.Util;
import sgdk.rescomp.type.Basics.Compression;
import sgdk.rescomp.type.Basics.TileOrdering;
import sgdk.rescomp.type.TMX.TMXMap;
import sgdk.rescomp.type.TSX.TSXTileset;
import sgdk.rescomp.type.Tile;
import sgdk.tool.FileUtil;
import sgdk.tool.ImageUtil;
import sgdk.tool.StringUtil;

/**
 * Custom processor for MAP_AUTO_PALETTE resource type
 * Automatically extracts palette from tileset image and generates palette resource
 */
public class MapAutoPaletteProcessor implements Processor {
    
    private static final int PALETTE_OFFSET = 30; // 2 rows * 15 columns of 16x16 tiles
    
    @Override
    public String getId() {
        return "MAP_AUTO_PALETTE";
    }

    /**
     * Compose the full map image using the TMX data and tileset images without cropping the palette area.
     */
    private byte[] composeMapImage(TMXMap tmx) throws Exception {
        final int mapImageW = tmx.w * tmx.tileSize;
        final int mapImageH = tmx.h * tmx.tileSize;
        final byte[] mapImage = new byte[mapImageW * mapImageH];

        // build tileset image cache (no palette cropping)
        final java.util.Map<TSXTileset, byte[]> tilesetImages = new java.util.HashMap<>();
        for (TSXTileset tsx : tmx.usedTilesets) {
            tilesetImages.put(tsx, tsx.getTilesetImage8bpp(false));
        }

        final byte[] baseTile = new byte[tmx.tileSize * tmx.tileSize];
        final byte[] transformedTile = new byte[tmx.tileSize * tmx.tileSize];
        final int baseTileSize = (tmx.tileSize / 8);

        int ind = 0;
        for (int yt = 0; yt < tmx.h; yt++) {
            for (int xt = 0; xt < tmx.w; xt++) {
                final int tile = tmx.map[ind];
                final int tileInd = tile & 0xFFFFFF;
                final short tileAttr = (short) ((tile >> 16) & 0xFFFF);

                final boolean hflip = (tileAttr & sgdk.rescomp.type.Tile.TILE_HFLIP_MASK) != 0;
                final boolean vflip = (tileAttr & sgdk.rescomp.type.Tile.TILE_VFLIP_MASK) != 0;

                byte[] imageTile;

                if (tileInd == 0) {
                    java.util.Arrays.fill(baseTile, (byte) 0);
                    imageTile = baseTile;
                } else {
                    // find tileset for this tile by range
                    TSXTileset tsx = null;
                    for (TSXTileset t : tmx.usedTilesets) {
                        if (t.containsTile(tileInd)) { tsx = t; break; }
                    }
                    if (tsx == null) {
                        throw new Exception("Cannot find tileset for tile index " + tileInd + " while composing map image.");
                    }

                    final int relativeTileInd = tileInd - tsx.startTileIndex;
                    final int tilesetImgW = tsx.imageTileWidth * tmx.tileSize;
                    final int tilesetImgH = tsx.imageTileHeigt * tmx.tileSize;

                    imageTile = Tile.getImageTile(tilesetImages.get(tsx), tilesetImgW, tilesetImgH, relativeTileInd, tmx.tileSize, baseTile);
                }

                // flips
                if (hflip || vflip) {
                    imageTile = Tile.transformTile(imageTile, tmx.tileSize, hflip, vflip, false, transformedTile);
                }

                // priority map application (8x8 based)
                int prioInd = ((yt * tmx.w * baseTileSize) * baseTileSize) + (xt * baseTileSize);
                for (int j = 0; j < baseTileSize; j++) {
                    for (int i = 0; i < baseTileSize; i++) {
                        if (tmx.prioMap[prioInd]) {
                            Tile.setPrioTile(imageTile, tmx.tileSize, i * 8, j * 8, 8);
                        }
                        prioInd++;
                    }
                    prioInd += (tmx.w * baseTileSize) - baseTileSize;
                }

                // blit tile to map image
                Tile.copyTile(mapImage, mapImageW, imageTile, xt * tmx.tileSize, yt * tmx.tileSize, tmx.tileSize);

                ind++;
            }
        }

        return mapImage;
    }
    
    @Override
    public Resource execute(String[] fields) throws Exception {
        if (fields.length < 4) {
            System.out.println("Wrong MAP_AUTO_PALETTE definition");
            System.out.println("MAP_AUTO_PALETTE name \"tmx_file\" \"layer_id\" [ts_compression [map_compression [map_base [ordering]]]]");
            return null;
        }

        // get resource id
        final String id = fields[1];
        // get input file
        final String fileIn = FileUtil.adjustPath(Compiler.resDir, fields[2]);
        // get layer name
        final String layerName = fields[3];
        // get compression value
        Compression tileSetCompression = Compression.NONE;
        if (fields.length >= 5)
            tileSetCompression = Util.getCompression(fields[4]);
        Compression mapCompression = Compression.NONE;
        if (fields.length >= 6)
            mapCompression = Util.getCompression(fields[5]);
        // get map base
        int mapBase = 0;
        if (fields.length >= 7)
            mapBase = StringUtil.parseInt(fields[6], 0);
        // get tile ordering value
        TileOrdering order = TileOrdering.ROW;
        if (fields.length >= 8)
            order = Util.getTileOrdering(fields[7]);

        System.out.println("MapAutoPaletteProcessor: Processing " + fileIn);
        System.out.println("  Parameters:");
        System.out.println("    Map base: " + mapBase);
        System.out.println("    Map compression: " + mapCompression);
        System.out.println("    Layer name: " + layerName);
        System.out.println("    Tileset compression: " + tileSetCompression);
        System.out.println("    Order: " + order);
        
        // Extract tileset image path from TMX (read directly from XML to avoid TMXMap conflicts)
        String tilesetImagePath = extractTilesetImagePathDirectly(fileIn);
        System.out.println("  Tileset image: " + tilesetImagePath);
        
        // Create modified image with palette data in memory
        int[] modifiedPixels = createImageWithPaletteInMemory(tilesetImagePath);
        System.out.println("    Created modified image in memory");
        
        // Get the actual image dimensions from the modified pixels
        ImageUtil.BasicImageInfo originalImgInfo = ImageUtil.getBasicInfo(tilesetImagePath);
        int imageWidth = originalImgInfo.w;
        int imageHeight = originalImgInfo.h + 32; // Add palette area
        
        // Create temporary files for processing
        String tempImagePath = createTempImageFile(modifiedPixels, imageWidth, imageHeight, tilesetImagePath);
        System.out.println("    Created temporary image file: " + tempImagePath);
        System.out.println("    Temporary image dimensions: " + imageWidth + "x" + imageHeight + " = " + (imageWidth * imageHeight) + " pixels");
        
        // Create modified TMX content in memory with the correct temp image path
        String modifiedTmxContent = createModifiedTmxContentInMemory(fileIn, tempImagePath, imageHeight);
        System.out.println("    Created modified TMX content in memory");
        
        String tempTmxPath = createTempTmxFile(modifiedTmxContent, fileIn);
        System.out.println("    Created temporary TMX file: " + tempTmxPath);
        
        // Debug: Show the first few lines of the modified TMX content
        String[] tmxLines = modifiedTmxContent.split("\n");
        System.out.println("    Modified TMX file preview:");
        for (int i = 0; i < Math.min(10, tmxLines.length); i++) {
            System.out.println("      " + tmxLines[i]);
        }
        if (tmxLines.length > 10) {
            System.out.println("      ... (and " + (tmxLines.length - 10) + " more lines)");
        }
        
        sgdk.rescomp.resource.Map result = null;
        try {
            // Verify the temporary files exist and have correct content
            File tempImageFile = new File(tempImagePath);
            File tempTmxFile = new File(tempTmxPath);
            
            System.out.println("    Debug: Temporary image file exists: " + tempImageFile.exists() + ", size: " + tempImageFile.length());
            System.out.println("    Debug: Temporary TMX file exists: " + tempTmxFile.exists() + ", size: " + tempTmxFile.length());
            
            // Create a new TMXMap with the modified content
            System.out.println("    Debug: Creating TMXMap with path: " + tempTmxPath);
            TMXMap modifiedTmxMap = new TMXMap(tempTmxPath, layerName);
            
            System.out.println("    Debug: TMXMap created successfully");
            System.out.println("    Debug: TMXMap dimensions: " + modifiedTmxMap.w + "x" + modifiedTmxMap.h + ", tileSize: " + modifiedTmxMap.tileSize);
            
            // get tilesets for this modified TMX map
            final List<Tileset> tilesets = modifiedTmxMap.getTilesets(id, tileSetCompression, false, order);
            
            System.out.println("    Debug: Creating separate palette resource");
            
            // Create a separate palette resource using the temporary image
            sgdk.rescomp.resource.Palette paletteResource = new sgdk.rescomp.resource.Palette(id + "_palette", tempImagePath);
            
            // Add the palette resource to the global resource list
            sgdk.rescomp.Compiler.addResource(paletteResource);
            System.out.println("    Debug: Added palette resource: " + id + "_palette");
            
            System.out.println("    Debug: Building Map from TMX-composed map image");

            // Compose the full map image (8bpp with palette/prio in upper bits),
            // using non-cropped tileset images to match the modified image height
            byte[] mapImage = composeMapImage(modifiedTmxMap);
            int mapImageWidth = modifiedTmxMap.w * modifiedTmxMap.tileSize;
            int mapImageHeight = modifiedTmxMap.h * modifiedTmxMap.tileSize;

            System.out.println("    Debug: Composed map image dimensions: " + mapImageWidth + "x" + mapImageHeight +
                    " = " + (mapImageWidth * mapImageHeight) + " pixels");

            // Create Map directly from the composed image
            result = new sgdk.rescomp.resource.Map(
                    id,
                    mapImage,
                    mapImageWidth,
                    mapImageHeight,
                    mapBase,
                    2,
                    tilesets,
                    mapCompression,
                    true);

            System.out.println("    Debug: Map composed from TMX image successfully");
            
        } finally {
            // Clean up temporary files
            new File(tempImagePath).delete();
            new File(tempTmxPath).delete();
        }
        
        System.out.println("MapAutoPaletteProcessor: Successfully created map with auto palette");
        return result;
    }
    
    /**
     * Extract tileset image path from TMX file directly from XML
     */
    private String extractTilesetImagePathDirectly(String tmxPath) throws Exception {
        // Parse the TMX file directly using XML DOM
        DocumentBuilderFactory factory = DocumentBuilderFactory.newInstance();
        DocumentBuilder builder = factory.newDocumentBuilder();
        Document doc = builder.parse(new File(tmxPath));
        doc.getDocumentElement().normalize();

        // Get the first tileset's image source
        NodeList tilesets = doc.getElementsByTagName("tileset");
        if (tilesets.getLength() > 0) {
            Element tileset = (Element) tilesets.item(0);
            NodeList images = tileset.getElementsByTagName("image");
            if (images.getLength() > 0) {
                Element image = (Element) images.item(0);
                String source = image.getAttribute("source");
                
                // Convert relative path to absolute path
                String tmxDir = new File(tmxPath).getParent();
                return tmxDir + File.separator + source;
            }
        }
        
        throw new Exception("Could not find tileset image in TMX file: " + tmxPath);
    }
    
    /**
     * Helper class to hold color and its frequency weight
     */
    private static class ColorWithWeight {
        final int color;
        final int weight;
        
        ColorWithWeight(int color, int weight) {
            this.color = color;
            this.weight = weight;
        }
    }
    
    /**
     * Helper class to represent a color box for median cut
     */
    private static class ColorBox {
        final List<ColorWithWeight> colors;
        final int minR, maxR, minG, maxG, minB, maxB;
        
        ColorBox(List<ColorWithWeight> colors) {
            this.colors = colors;
            
            // Calculate bounding box
            int minR = 255, maxR = 0, minG = 255, maxG = 0, minB = 255, maxB = 0;
            for (ColorWithWeight cw : colors) {
                int r = (cw.color >> 16) & 0xFF;
                int g = (cw.color >> 8) & 0xFF;
                int b = cw.color & 0xFF;
                
                minR = Math.min(minR, r);
                maxR = Math.max(maxR, r);
                minG = Math.min(minG, g);
                maxG = Math.max(maxG, g);
                minB = Math.min(minB, b);
                maxB = Math.max(maxB, b);
            }
            
            this.minR = minR;
            this.maxR = maxR;
            this.minG = minG;
            this.maxG = maxG;
            this.minB = minB;
            this.maxB = maxB;
        }
        
        int getLongestDimension() {
            int rRange = maxR - minR;
            int gRange = maxG - minG;
            int bRange = maxB - minB;
            
            if (rRange >= gRange && rRange >= bRange) return 0; // Red
            if (gRange >= rRange && gRange >= bRange) return 1; // Green
            return 2; // Blue
        }
        
        int getTotalWeight() {
            int total = 0;
            for (ColorWithWeight cw : colors) {
                total += cw.weight;
            }
            return total;
        }
    }
    
    /**
     * Median cut algorithm for color quantization
     * Divides the color space into boxes and finds representative colors
     */
    private List<Integer> medianCut(List<ColorWithWeight> colors, int targetColors) {
        List<ColorBox> boxes = new ArrayList<>();
        boxes.add(new ColorBox(colors));
        
        // Keep splitting boxes until we have enough colors
        while (boxes.size() < targetColors && !boxes.isEmpty()) {
            // Find the box with the highest total weight
            ColorBox largestBox = null;
            int maxWeight = 0;
            
            for (ColorBox box : boxes) {
                int weight = box.getTotalWeight();
                if (weight > maxWeight) {
                    maxWeight = weight;
                    largestBox = box;
                }
            }
            
            if (largestBox == null || largestBox.colors.size() <= 1) {
                break; // Can't split further
            }
            
            // Remove the largest box
            boxes.remove(largestBox);
            
            // Split the box along its longest dimension
            int dimension = largestBox.getLongestDimension();
            
            // Sort colors by the chosen dimension
            List<ColorWithWeight> sortedColors = new ArrayList<>(largestBox.colors);
            final int dim = dimension;
            sortedColors.sort((a, b) -> {
                int aVal = (dim == 0) ? ((a.color >> 16) & 0xFF) : 
                          (dim == 1) ? ((a.color >> 8) & 0xFF) : (a.color & 0xFF);
                int bVal = (dim == 0) ? ((b.color >> 16) & 0xFF) : 
                          (dim == 1) ? ((b.color >> 8) & 0xFF) : (b.color & 0xFF);
                return Integer.compare(aVal, bVal);
            });
            
            // Find median by weight
            int totalWeight = largestBox.getTotalWeight();
            int medianWeight = totalWeight / 2;
            int currentWeight = 0;
            int medianIndex = 0;
            
            for (int i = 0; i < sortedColors.size(); i++) {
                currentWeight += sortedColors.get(i).weight;
                if (currentWeight >= medianWeight) {
                    medianIndex = i;
                    break;
                }
            }
            
            // Split into two boxes
            List<ColorWithWeight> leftColors = sortedColors.subList(0, medianIndex + 1);
            List<ColorWithWeight> rightColors = sortedColors.subList(medianIndex + 1, sortedColors.size());
            
            if (!leftColors.isEmpty()) {
                boxes.add(new ColorBox(leftColors));
            }
            if (!rightColors.isEmpty()) {
                boxes.add(new ColorBox(rightColors));
            }
        }
        
        // Extract representative colors from each box
        List<Integer> result = new ArrayList<>();
        for (ColorBox box : boxes) {
            if (!box.colors.isEmpty()) {
                // Calculate weighted average color for this box
                long totalR = 0, totalG = 0, totalB = 0, totalWeight = 0;
                
                for (ColorWithWeight cw : box.colors) {
                    int r = (cw.color >> 16) & 0xFF;
                    int g = (cw.color >> 8) & 0xFF;
                    int b = cw.color & 0xFF;
                    
                    totalR += (long) r * cw.weight;
                    totalG += (long) g * cw.weight;
                    totalB += (long) b * cw.weight;
                    totalWeight += cw.weight;
                }
                
                if (totalWeight > 0) {
                    int avgR = (int) (totalR / totalWeight);
                    int avgG = (int) (totalG / totalWeight);
                    int avgB = (int) (totalB / totalWeight);
                    
                    result.add((avgR << 16) | (avgG << 8) | avgB);
                }
            }
        }
        
        // Ensure we have exactly targetColors (or less if not enough input colors)
        while (result.size() > targetColors) {
            result.remove(result.size() - 1);
        }
        
        return result;
    }
    
    /**
     * Check if a color is transparent or very close to transparent
     * @param color ARGB color value
     * @return true if the color is transparent or nearly transparent
     */
    private boolean isTransparentColor(int color) {
        // Extract alpha channel (most significant byte)
        int alpha = (color >> 24) & 0xFF;
        
        // Consider colors with alpha < 128 as transparent
        // This includes fully transparent (alpha = 0) and semi-transparent colors
        return alpha < 128;
    }
    
    /**
     * Create image with palette data embedded in memory
     */
    private int[] createImageWithPaletteInMemory(String imagePath) throws Exception {
        // Load original image
        ImageUtil.BasicImageInfo imgInfo = ImageUtil.getBasicInfo(imagePath);
        int originalWidth = imgInfo.w;
        int originalHeight = imgInfo.h;
        
        System.out.println("    Original image: " + originalWidth + "x" + originalHeight);
        
        // Load original pixels
        int[] originalPixels = ImageUtil.getARGBPixels(imagePath);
        
        // Extract unique colors and their frequencies, excluding transparent colors
        java.util.Map<Integer, Integer> colorFrequency = new HashMap<>();
        for (int pixel : originalPixels) {
            // Skip transparent colors (fully transparent or very close to transparent)
            if (isTransparentColor(pixel)) {
                continue;
            }
            colorFrequency.put(pixel, colorFrequency.getOrDefault(pixel, 0) + 1);
        }
        
        System.out.println("    Found " + colorFrequency.size() + " unique colors");
        
        int[] paletteColors;
        int numColors;
        
        if (colorFrequency.size() < 16) {
            // If we have fewer than 16 colors, use all of them without sorting
            System.out.println("    Using all colors without sorting (< 16 colors)");
            numColors = colorFrequency.size();
            paletteColors = new int[numColors + 1]; // +1 for transparent color
            
            // Set transparent color as first entry (fully transparent black)
            paletteColors[0] = 0x00000000;
            
            // Add the existing colors after the transparent color
            int index = 1;
            for (Integer color : colorFrequency.keySet()) {
                paletteColors[index++] = color;
            }
            
            numColors++; // Include transparent color in count
        } else {
            // Use median cut algorithm to select top 15 colors
            System.out.println("    Using median cut algorithm for color quantization");
            numColors = Math.min(15, colorFrequency.size());
            paletteColors = new int[numColors + 1]; // +1 for transparent color
            
            // Set transparent color as first entry (fully transparent black)
            paletteColors[0] = 0x00000000;
            
            // Convert color frequency map to list of colors with weights
            List<ColorWithWeight> colorsWithWeights = new ArrayList<>();
            for (java.util.Map.Entry<Integer, Integer> entry : colorFrequency.entrySet()) {
                colorsWithWeights.add(new ColorWithWeight(entry.getKey(), entry.getValue()));
            }
            
            // Apply median cut algorithm to select the best colors
            List<Integer> selectedColors = medianCut(colorsWithWeights, numColors);
            
            // Add the selected colors after the transparent color
            for (int i = 0; i < selectedColors.size(); i++) {
                paletteColors[i + 1] = selectedColors.get(i);
            }
            
            numColors++; // Include transparent color in count
        }
        
        System.out.println("    Selected " + numColors + " colors for palette");
        
        // Create new image with palette area
        int newHeight = originalHeight + 32; // Add 4 rows of 8x8 tiles
        int[] newPixels = new int[originalWidth * newHeight];
        
        // Fill palette area (top 4 rows)
        for (int row = 0; row < 4; row++) {
            for (int col = 0; col < 16; col++) {
                int colorIndex = row * 16 + col;
                if (colorIndex < numColors) {
                    int color = paletteColors[colorIndex];
                    // Fill 8x8 tile with solid color
                    for (int y = 0; y < 8; y++) {
                        for (int x = 0; x < 8; x++) {
                            int pixelX = col * 8 + x;
                            int pixelY = row * 8 + y;
                            if (pixelX < originalWidth && pixelY < 32) {
                                newPixels[pixelY * originalWidth + pixelX] = color;
                            }
                        }
                    }
                }
            }
        }
        
        // Copy original image below palette area, using closest color from palette
        for (int y = 0; y < originalHeight; y++) {
            for (int x = 0; x < originalWidth; x++) {
                int newY = y + 32; // Offset by palette area
                if (newY < newHeight) {
                    int originalColor = originalPixels[y * originalWidth + x];
                    int closestColor = findClosestColor(originalColor, paletteColors);
                    newPixels[newY * originalWidth + x] = closestColor;
                }
            }
        }
        
        return newPixels;
    }
    
    /**
     * Find the closest color in the palette to the given color using Euclidean distance in RGB space
     */
    private int findClosestColor(int targetColor, int[] paletteColors) {
        if (paletteColors.length == 0) {
            return targetColor;
        }
        
        // Extract RGB components of target color
        int targetR = (targetColor >> 16) & 0xFF;
        int targetG = (targetColor >> 8) & 0xFF;
        int targetB = targetColor & 0xFF;
        
        int closestColor = paletteColors[0];
        double minDistance = Double.MAX_VALUE;
        
        for (int paletteColor : paletteColors) {
            // Extract RGB components of palette color
            int paletteR = (paletteColor >> 16) & 0xFF;
            int paletteG = (paletteColor >> 8) & 0xFF;
            int paletteB = paletteColor & 0xFF;
            
            // Calculate Euclidean distance in RGB space
            double distance = Math.sqrt(
                Math.pow(targetR - paletteR, 2) +
                Math.pow(targetG - paletteG, 2) +
                Math.pow(targetB - paletteB, 2)
            );
            
            if (distance < minDistance) {
                minDistance = distance;
                closestColor = paletteColor;
            }
        }
        
        return closestColor;
    }
    
    /**
     * Create temporary image file for processing
     */
    private String createTempImageFile(int[] pixels, int width, int height, String originalImagePath) throws Exception {
        // Create a BufferedImage from the pixel data
        java.awt.image.BufferedImage image = new java.awt.image.BufferedImage(width, height, java.awt.image.BufferedImage.TYPE_INT_ARGB);
        
        // Set pixels in the image
        for (int y = 0; y < height; y++) {
            for (int x = 0; x < width; x++) {
                int pixel = pixels[y * width + x];
                image.setRGB(x, y, pixel);
            }
        }
        
        // Create temporary file in the same directory as the TMX file
        String tempFileName = "temp_" + System.currentTimeMillis() + "_" + new File(originalImagePath).getName();
        String tmxDir = new File(originalImagePath).getParent();
        String tempPath = tmxDir + File.separator + tempFileName;
        
        // Save the image as PNG
        File tempFile = new File(tempPath);
        javax.imageio.ImageIO.write(image, "PNG", tempFile);
        
        // Verify the image was created correctly
        System.out.println("    Saved temporary image: " + tempPath);
        System.out.println("    Image file size: " + tempFile.length() + " bytes");
        
        return tempPath;
    }
    
    /**
     * Create modified TMX content using proper XML DOM manipulation
     */
    private String createModifiedTmxContentInMemory(String originalTmxPath, String tempImagePath, int newHeight) throws Exception {
        System.out.println("    Processing TMX file with XML DOM...");
        
        // Parse the original TMX file
        DocumentBuilderFactory factory = DocumentBuilderFactory.newInstance();
        DocumentBuilder builder = factory.newDocumentBuilder();
        Document doc = builder.parse(new File(originalTmxPath));
        doc.getDocumentElement().normalize();
        
        // Update tileset image reference
        NodeList tilesets = doc.getElementsByTagName("tileset");
        for (int i = 0; i < tilesets.getLength(); i++) {
            Element tileset = (Element) tilesets.item(i);
            NodeList images = tileset.getElementsByTagName("image");
            if (images.getLength() > 0) {
                Element image = (Element) images.item(0);
                String originalImageName = new File(extractTilesetImagePathDirectly(originalTmxPath)).getName();
                String tempImageName = new File(tempImagePath).getName();
                
                // Only update the main tileset (first one), not collision tilesets
                if (i == 0) {
                    // Update source attribute
                    image.setAttribute("source", tempImageName);
                    
                    // Update width attribute (should remain the same)
                    image.setAttribute("width", "240");
                    
                    // Update height attribute
                    image.setAttribute("height", String.valueOf(newHeight));
                    
                    // Update tilecount attribute to account for palette area
                    String originalTileCount = tileset.getAttribute("tilecount");
                    if (originalTileCount != null && !originalTileCount.isEmpty()) {
                        int originalCount = Integer.parseInt(originalTileCount);
                        int newCount = originalCount + PALETTE_OFFSET;
                        tileset.setAttribute("tilecount", String.valueOf(newCount));
                        System.out.println("    Updated main tileset tilecount: " + originalCount + " -> " + newCount);
                    }
                    
                    // Update columns attribute to account for palette area
                    String originalColumns = tileset.getAttribute("columns");
                    if (originalColumns != null && !originalColumns.isEmpty()) {
                        int originalCols = Integer.parseInt(originalColumns);
                        // Since we added 2 rows of 16x16 tiles, and each row has 15 columns,
                        // the total number of columns remains the same (15)
                        int newCols = 15; // This should remain the same
                        tileset.setAttribute("columns", String.valueOf(newCols));
                        System.out.println("    Updated main tileset columns: " + originalCols + " -> " + newCols);
                    }
                    
                    System.out.println("    Updated main tileset image: " + originalImageName + " -> " + tempImageName);
                    System.out.println("    Updated main tileset image height: 128 -> " + newHeight);
                } else {
                    System.out.println("    Skipping collision tileset " + (i + 1) + " (keeping original settings)");
                }
            }
        }
        
        // Process tile data in all layers
        NodeList layers = doc.getElementsByTagName("layer");
        int totalTilesProcessed = 0;
        int totalTilesAdjusted = 0;
        
        for (int layerIndex = 0; layerIndex < layers.getLength(); layerIndex++) {
            Element layer = (Element) layers.item(layerIndex);
            NodeList dataNodes = layer.getElementsByTagName("data");
            
            for (int dataIndex = 0; dataIndex < dataNodes.getLength(); dataIndex++) {
                Element dataElement = (Element) dataNodes.item(dataIndex);
                
                // Get the text content (CSV data)
                NodeList textNodes = dataElement.getChildNodes();
                for (int textIndex = 0; textIndex < textNodes.getLength(); textIndex++) {
                    Node textNode = textNodes.item(textIndex);
                    if (textNode.getNodeType() == Node.TEXT_NODE) {
                        String csvData = textNode.getTextContent();
                        String[] tileIds = csvData.split(",");
                        
                        StringBuilder adjustedCsv = new StringBuilder();
                        for (int tileIndex = 0; tileIndex < tileIds.length; tileIndex++) {
                            String tileIdStr = tileIds[tileIndex].trim();
                            totalTilesProcessed++;
                            
                            if (tileIdStr.matches("\\d+")) {
                                int tileId = Integer.parseInt(tileIdStr);
                                if (tileId > 0) {
                                    int originalTileId = tileId;
                                    tileId += PALETTE_OFFSET;
                                    totalTilesAdjusted++;
                                    
                                    // Debug logging for first few tiles
                                    if (totalTilesAdjusted <= 10) {
                                        System.out.println("    Tile ID adjusted: " + originalTileId + " -> " + tileId);
                                    }
                                }
                                adjustedCsv.append(tileId);
                            } else {
                                adjustedCsv.append(tileIdStr);
                            }
                            
                            if (tileIndex < tileIds.length - 1) {
                                adjustedCsv.append(",");
                            }
                        }
                        
                        // Replace the text content
                        textNode.setTextContent(adjustedCsv.toString());
                    }
                }
            }
        }
        
        System.out.println("    Tile processing summary:");
        System.out.println("      Total tiles processed: " + totalTilesProcessed);
        System.out.println("      Total tiles adjusted: " + totalTilesAdjusted);
        System.out.println("      Offset applied: +" + PALETTE_OFFSET);
        
        // Convert back to string
        TransformerFactory transformerFactory = TransformerFactory.newInstance();
        Transformer transformer = transformerFactory.newTransformer();
        DOMSource source = new DOMSource(doc);
        java.io.StringWriter writer = new java.io.StringWriter();
        StreamResult result = new StreamResult(writer);
        transformer.transform(source, result);
        
        return writer.toString();
    }
    
    /**
     * Create temporary TMX file for processing
     */
    private String createTempTmxFile(String tmxContent, String originalTmxPath) throws Exception {
        // Create temporary file in the same directory as the original TMX file
        String tempFileName = "temp_" + System.currentTimeMillis() + "_" + new File(originalTmxPath).getName();
        String tmxDir = new File(originalTmxPath).getParent(); // Get parent directory of original TMX
        String tempPath = tmxDir + File.separator + tempFileName; // Place temp file in TMX directory
        
        // Write the modified TMX content
        try (FileWriter writer = new FileWriter(tempPath)) {
            writer.write(tmxContent);
        }
        
        return tempPath;
    }
}
