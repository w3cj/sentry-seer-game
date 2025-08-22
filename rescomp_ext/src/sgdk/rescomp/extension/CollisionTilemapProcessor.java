package sgdk.rescomp.extension;

import java.security.InvalidParameterException;
import java.util.List;

import sgdk.rescomp.Compiler;
import sgdk.rescomp.Processor;
import sgdk.rescomp.Resource;
import sgdk.rescomp.resource.Tileset;
import sgdk.rescomp.tool.Util;
import sgdk.rescomp.type.Basics.Compression;
import sgdk.rescomp.type.Basics.TileOrdering;
import sgdk.rescomp.type.TMX.TMXMap;
import sgdk.tool.FileUtil;
import sgdk.tool.StringUtil;

public class CollisionTilemapProcessor implements Processor
{
    @Override
    public String getId()
    {
        return "COLLISION_TILEMAP";
    }

    @Override
    public Resource execute(String[] fields) throws Exception
    {
        if (fields.length < 4)
        {
            System.out.println("Wrong COLLISION_TILEMAP definition");
            System.out.println("COLLISION_TILEMAP name \"tmx_file\" \"layer_name\" [compression [map_base [ordering]]]");
            System.out.println("  name              Collision tilemap variable name");
            System.out.println("  tmx_file          path of the input TMX file (TMX Tiled file)");
            System.out.println("  layer_name        layer name we want to extract collision data from");
            System.out.println("  compression       compression type for collision data, accepted values:");
            System.out.println("                       -1 / BEST / AUTO = use best compression");
            System.out.println("                        0 / NONE        = no compression (default)");
            System.out.println("                        1 / APLIB       = aplib library (good compression ratio but slow)");
            System.out.println("                        2 / FAST / LZ4W = custom lz4 compression (average compression ratio but fast)");
            System.out.println("  map_base          define the base tilemap value, useful to set a default priority, palette and base tile index offset");
            System.out.println("  ordering          define the tilemap process order, accepted values:");
            System.out.println("                        ROW             = process per row (default)");
            System.out.println("                        COLUMN          = process per column");

            return null;
        }

        // get resource id
        final String id = fields[1];
        // get input file
        final String fileIn = FileUtil.adjustPath(Compiler.resDir, fields[2]);

        // add resource file (used for deps generation)
        Compiler.addResourceFile(fileIn);

        // get layer name
        final String layerName = fields[3];
        // get compression value
        Compression compression = Compression.NONE;
        if (fields.length >= 5)
            compression = Util.getCompression(fields[4]);
        // get map base
        int mapBase = 0;
        if (fields.length >= 6)
            mapBase = StringUtil.parseInt(fields[5], 0);
        // get tile ordering value
        TileOrdering order = TileOrdering.ROW;
        if (fields.length >= 7)
            order = Util.getTileOrdering(fields[6]);

        System.out.println("CollisionTilemapProcessor: Processing COLLISION_TILEMAP resource '" + id + "'");
        System.out.println("  File: " + fileIn);
        System.out.println("  Layer: " + layerName);
        
        // build enhanced TMX map for collision processing
        final CollisionTMXMap collisionTmxMap = new CollisionTMXMap(fileIn, layerName);
        
        // get tilesets for this TMX map (including collision tilesets)
        final List<Tileset> tilesets = collisionTmxMap.getTilesets(id, compression, false, order);
        System.out.println("  Found " + tilesets.size() + " tilesets");

        // then build CollisionTilemap from enhanced TMX Map
        CollisionTilemap result = CollisionTilemap.getCollisionTilemap(id, new Tileset(tilesets), mapBase, 
                collisionTmxMap.getCollisionMapImage(), 
                collisionTmxMap.w,
                collisionTmxMap.h, 
                compression, order);
                
        System.out.println("CollisionTilemapProcessor: Successfully created collision tilemap");
        return result;
    }
}
