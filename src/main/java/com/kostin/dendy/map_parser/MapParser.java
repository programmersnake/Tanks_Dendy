package com.kostin.dendy.map_parser;

import lombok.SneakyThrows;
import lombok.extern.slf4j.Slf4j;

import java.io.*;
import java.nio.file.Paths;
import java.util.ArrayList;
import java.util.List;
import java.util.stream.Stream;

@Slf4j
public class MapParser {

    private String pathToMaps = Paths.get( "src/main/resources/maps/" ).toAbsolutePath().toString();

    @SneakyThrows
    public List<String> parseMapFile(int mapLVL) {
        List<String> elementsFromMap = new ArrayList<>();

        File mapFile = new File( Paths.get( "src/main/resources/maps/" + "LVL" + mapLVL + ".map" ).toAbsolutePath().toString() );
        BufferedReader reader = new BufferedReader( new FileReader( mapFile ) );
        Stream<String> lines = reader.lines();
        lines.forEach( line -> {
            String[] splitStrings = line.split( " " );
            for (String string : splitStrings) {
                elementsFromMap.add( string );
            }
        } );
        reader.close();

        return elementsFromMap;
    }

    @SneakyThrows
    public void saveNewMap(List<String> mapToSave) {
        int mapLVL = new File( pathToMaps ).listFiles().length + 1;
        File mapFile = new File( Paths.get( "src/main/resources/maps/" + "LVL" + mapLVL + ".map" ).toAbsolutePath().toString() );
        BufferedWriter writer = new BufferedWriter( new FileWriter( mapFile ) );

        for (int i = 0; i < 225; i += 15) {
            if ( i != 0 )
                writer.newLine();
            String lineToSave = "";
            for (int j = 0; j < 15; j++) {
                String s = mapToSave.get( i + j );
                lineToSave += (s + " ");
            }
            writer.write( lineToSave );
        }

        log.info( "The new map was saved. Path:{} ", mapFile.getPath() );

        writer.flush();
        writer.close();
    }
}

