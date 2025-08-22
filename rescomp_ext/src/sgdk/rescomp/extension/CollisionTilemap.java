package sgdk.rescomp.extension;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.util.ArrayList;
import java.util.List;

import sgdk.rescomp.Compiler;
import sgdk.rescomp.Resource;
import sgdk.rescomp.resource.Bin;
import sgdk.rescomp.resource.Tilemap;
import sgdk.rescomp.resource.Tileset;
import sgdk.rescomp.tool.Util;
import sgdk.rescomp.type.Basics.Compression;
import sgdk.rescomp.type.Basics.TileOrdering;
import sgdk.tool.ImageUtil;

public class CollisionTilemap extends Resource
{
    private int[] collisionData;
    private int collisionWidth;
    private int collisionHeight;
    private Compression compression;
    
    public CollisionTilemap(String id, int[] collisionData, int w, int h, Compression compression) throws Exception
    {
        super(id);
        
        // Store our collision data
        this.collisionData = collisionData;
        this.collisionWidth = w;
        this.collisionHeight = h;
        this.compression = compression;
    }
    
    /**
     * Create a collision tilemap from TMX data
     */
    public static CollisionTilemap getCollisionTilemap(String id, Tileset tileset, int mapBase, int[] mapImage, int w, int h, Compression compression, TileOrdering order) throws Exception
    {
        // Create the collision tilemap with our collision data
        CollisionTilemap collisionTilemap = new CollisionTilemap(id, mapImage, w, h, compression);
        
        // Add debug output for collision processing
        if (Compiler.DAGame)
        {
            System.out.println("CollisionTilemap: Created collision tilemap '" + id + "'");
            System.out.println("  Dimensions: " + w + "x" + h + " tiles");
            System.out.println("  Compression: " + compression);
            System.out.println("  Order: " + order);
            
            // Count collision tiles
            int groundTiles = 0;
            int ladderTiles = 0;
            int platformTiles = 0;
            int emptyTiles = 0;
            int otherTiles = 0;
            
            for (int tileValue : mapImage)
            {
                switch (tileValue)
                {
                    case 1: groundTiles++; break;      // GROUND_TILE
                    case 2: ladderTiles++; break;      // LADDER_TILE
                    case 4: platformTiles++; break;    // ONE_WAY_PLATFORM_TILE
                    case 0: emptyTiles++; break;      // No collision
                    default: otherTiles++; break;      // Other tiles
                }
            }
            
            System.out.println("  Collision tile counts:");
            System.out.println("    Ground tiles: " + groundTiles);
            System.out.println("    Ladder tiles: " + ladderTiles);
            System.out.println("    Platform tiles: " + platformTiles);
            System.out.println("    Empty tiles: " + emptyTiles);
            System.out.println("    Total tiles: " + mapImage.length);
        }
        
        return collisionTilemap;
    }
    
    @Override
    public void out(ByteArrayOutputStream out, StringBuilder data, StringBuilder header) throws IOException
    {
        System.out.println("CollisionTilemap: out() method called - outputting collision data");
        
        // Output our collision data directly
        data.append("    .align  2\n");
        data.append(id).append("_data:\n");
        
        // Output collision data as 16-bit words
        for (int i = 0; i < collisionData.length; i++)
        {
            if (i % 8 == 0)
            {
                data.append("    dc.w    ");
            }
            
            data.append("0x").append(String.format("%04x", collisionData[i]));
            
            if (i % 8 == 7 || i == collisionData.length - 1)
            {
                data.append("\n");
            }
            else
            {
                data.append(", ");
            }
        }
        
        data.append(id).append("_data_size = .-").append(id).append("_data\n\n");
        
        // Output header information as assembly (not C header)
        data.append("    .align  2\n");
        data.append("    .global ").append(id).append("\n");
        data.append(id).append(":\n");
        data.append("    dc.w    ").append(compression.ordinal()).append("\n");
        data.append("    dc.w    ").append(collisionWidth).append("\n");
        data.append("    dc.w    ").append(collisionHeight).append("\n");
        data.append("    dc.l    ").append(id).append("_data").append("\n");
        data.append(id).append("_size = .-").append(id).append("\n\n");
        
        // Output C header declaration
        header.append("extern const TileMap ").append(id).append(";\n");
        
        System.out.println("CollisionTilemap: Successfully output collision data");
    }
    
    @Override
    public int totalSize()
    {
        return collisionData.length;
    }
    
    @Override
    public int shallowSize()
    {
        return collisionData.length;
    }
    
    @Override
    public List<Bin> getInternalBinResources()
    {
        return new ArrayList<>();
    }
    
    @Override
    public int internalHashCode()
    {
        // Use a different hash code to distinguish from regular Tilemap
        return id.hashCode() ^ collisionData.length ^ 0x12345678;
    }
    
    @Override
    public boolean internalEquals(Object obj)
    {
        if (obj instanceof CollisionTilemap)
        {
            CollisionTilemap other = (CollisionTilemap) obj;
            return id.equals(other.id) && collisionData.length == other.collisionData.length;
        }
        return false;
    }
}
