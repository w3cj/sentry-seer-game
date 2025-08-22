package sgdk.rescomp.extension;

import java.util.ArrayList;
import java.util.Collections;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

import sgdk.rescomp.Compiler;
import sgdk.rescomp.resource.Tileset;
import sgdk.rescomp.type.Basics.Compression;
import sgdk.rescomp.type.Basics.TileOrdering;
import sgdk.rescomp.type.TMX;
import sgdk.rescomp.type.TSX.TSXTileset;

public class CollisionTMXMap extends TMX.TMXMap
{
    public CollisionTMXMap(String file, String layerName) throws Exception
    {
        super(file, layerName);
        
        System.out.println("CollisionTMXMap: Constructor called for file: " + file + ", layer: " + layerName);
        System.out.println("  Base TMX dimensions: " + w + "x" + h + ", tileSize: " + tileSize);
        System.out.println("  Map data length: " + (map != null ? map.length : 0));
        
        // Force include collision tilesets even if not referenced in layer data
        forceIncludeCollisionTilesets();
    }
    
    /**
     * Force include collision tilesets in the usedTilesets list
     * This ensures collision tilesets are processed even if the layer data is empty
     */
    private void forceIncludeCollisionTilesets()
    {
        Set<TSXTileset> collisionTilesets = new HashSet<>();
        
        // Find tilesets that might be collision tilesets
        // Look for tilesets with names containing "collision", "Collision", etc.
        for (TSXTileset tileset : tsxTilesets)
        {
            String tilesetName = tileset.toString().toLowerCase();
            if (tilesetName.contains("collision") || 
                tilesetName.contains("collisions") ||
                tilesetName.contains("collide") ||
                tilesetName.contains("hit") ||
                tilesetName.contains("solid"))
            {
                collisionTilesets.add(tileset);
            }
        }
        
        // Also include tilesets with specific tile ID ranges that are commonly used for collisions
        // (tile IDs 121-123 in our case)
        for (TSXTileset tileset : tsxTilesets)
        {
            if (tileset.startTileIndex >= 120 && tileset.startTileIndex <= 130)
            {
                collisionTilesets.add(tileset);
            }
        }
        
        // Add collision tilesets to usedTilesets if not already present
        for (TSXTileset collisionTileset : collisionTilesets)
        {
            if (!usedTilesets.contains(collisionTileset))
            {
                usedTilesets.add(collisionTileset);
            }
        }
        
        // Re-sort usedTilesets by startTileIndex
        if (usedTilesets.size() > 1)
            Collections.sort(usedTilesets);
            
        if (Compiler.DAGame)
        {
            System.out.println("CollisionTMXMap: Force included " + collisionTilesets.size() + " collision tilesets");
            System.out.println("Total used tilesets: " + usedTilesets.size());
        }
    }
    
    /**
     * Get the map image data with collision tile ID conversion
     * Converts TMX tile IDs (121-123) to collision values (1-4)
     */
    public int[] getCollisionMapImage()
    {
        System.out.println("CollisionTMXMap: getCollisionMapImage() called");
        System.out.println("  Processing " + map.length + " tiles");
        
        int[] collisionMap = new int[map.length];
        
        // Debug: Show first few raw tile values
        System.out.println("  First 10 raw tile values:");
        for (int i = 0; i < Math.min(10, map.length); i++)
        {
            int tileValue = map[i];
            int tileInd = tileValue & 0x1FFFFFFF; // TMX_TILE_IND_MASK value
            System.out.println("    Tile " + i + ": raw=" + tileValue + " (0x" + Integer.toHexString(tileValue) + "), masked=" + tileInd);
        }
        
        for (int i = 0; i < map.length; i++)
        {
            int tileValue = map[i];
            int tileInd = tileValue & 0x1FFFFFFF; // TMX_TILE_IND_MASK value
            
            // Convert TMX collision tile IDs to collision values
            int collisionValue = convertTileIdToCollisionValue(tileInd);
            
            // Store collision value in the map
            collisionMap[i] = collisionValue;
        }
        
        // Debug: Show first few converted values
        System.out.println("  First 10 converted collision values:");
        for (int i = 0; i < Math.min(10, collisionMap.length); i++)
        {
            System.out.println("    Tile " + i + ": " + collisionMap[i]);
        }
        
        return collisionMap;
    }
    
    /**
     * Convert TMX tile IDs to collision values
     * TMX has collision tiles with IDs 121, 122, 123
     * Collision system expects: 1=GROUND_TILE, 2=LADDER_TILE, 4=ONE_WAY_PLATFORM_TILE
     */
    private int convertTileIdToCollisionValue(int tileId)
    {
        int result;
        switch (tileId)
        {
            case 121: result = 1; break;  // GROUND_TILE
            case 122: result = 2; break;  // LADDER_TILE
            case 123: result = 4; break;  // ONE_WAY_PLATFORM_TILE
            default: result = tileId; break;   // Use the original tile ID
        }
        
        // Debug: Log non-zero conversions
        if (tileId != 0 && result != 0)
        {
            System.out.println("    Converting tile ID " + tileId + " to collision value " + result);
        }
        
        return result;
    }
}
