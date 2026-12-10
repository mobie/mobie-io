package org.embl.mobie.io.imagedata;

import bdv.viewer.SourceAndConverter;
import mpicbg.spim.data.sequence.VoxelDimensions;
import net.imglib2.RandomAccessibleInterval;
import org.junit.jupiter.api.Assumptions;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import software.amazon.awssdk.auth.credentials.DefaultCredentialsProvider;

import java.io.File;
import java.util.Arrays;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class PyramidalZarrJavaImageDataTest
{
    @Test
    public void openPlaty()
    {
        System.out.println( "openPlaty with PyramidalZarrJava" );
        long startTime = System.currentTimeMillis();

        PyramidalZarrJavaImageData< ? > imageData = new PyramidalZarrJavaImageData<>( "https://cba.buckets.embl.de/i2k-2020/platy-raw.ome.zarr" );
        int numDatasets = imageData.getNumDatasets();
        List< ? extends SourceAndConverter< ? > > sourcesAndConverters = imageData.getSourcesAndConverters();
        assertEquals( 1, numDatasets); // EM only (should also contain the labels?)
        RandomAccessibleInterval< ? > source = imageData.getSourcePair( 0 ).getA().getSource( 0, 0 );
        Object pixelValue = source.getAt( 0, 0, 0 );
        VoxelDimensions voxelDimensions = imageData.getSourcePair( 0 ).getB().getVoxelDimensions();
        assertNotNull( voxelDimensions );

        long endTime = System.currentTimeMillis();
        System.out.println( "openPlaty took " + ( endTime - startTime ) + " ms" );

        //BdvFunctions.show( sourcesAndConverters.get( 0 ) );
    }

    @Test
    public void openLocalBloscOMEZarr()
    {
        // Checks whether space characters in the path are tolerated
        System.out.println("openLocalBloscOMEZarr");

        String path = new File( "src/test/resources/images/blobs-blosc.ome.zarr" ).toString();
        try
        {
            PyramidalZarrJavaImageData< ? > n5ImageData = new PyramidalZarrJavaImageData<>( path );
            assertNotNull( n5ImageData.getSourcePair( 0 ).getB().getVoxelDimensions() );
        }
        catch ( Exception e )
        {
            throw new RuntimeException( e );
        }
    }

    @Test
    public void openLocalGZipOMEZarr()
    {
        // Checks whether space characters in the path are tolerated
        System.out.println("openLocalGZipOMEZarr");

        String path = new File( "src/test/resources/images/blobs.ome.zarr" ).toString();
        try
        {
            PyramidalZarrJavaImageData< ? > n5ImageData = new PyramidalZarrJavaImageData<>( path );
            assertNotNull( n5ImageData.getSourcePair( 0 ).getB().getVoxelDimensions() );
        }
        catch ( Exception e )
        {
            throw new RuntimeException( e );
        }
    }

    @Test
    public void openLocalGzipOMEZarrWithSpacesInThePath()
    {
        // Checks whether space characters in the path are tolerated
        System.out.println("openLocalGzipOMEZarrWithSpaces");

        String path = new File( "src/test/resources/images/blobs space.ome.zarr" ).toString();
        try
        {
            PyramidalZarrJavaImageData< ? > n5ImageData = new PyramidalZarrJavaImageData<>( path );
            assertNotNull( n5ImageData.getSourcePair( 0 ).getB().getVoxelDimensions() );
        }
        catch ( Exception e )
        {
            throw new RuntimeException( e );
        }
    }

    @Test
    public void openOMEZarr3FromS3()
    {
        System.out.println( "openOMEZarr3FromS3" );

        PyramidalZarrJavaImageData< ? > imageData = new PyramidalZarrJavaImageData<>( "https://livingobjects.ebi.ac.uk/idr/zarr/v0.5/idr0033A/BR00109990_C2.zarr/0/" );
        int numDatasets = imageData.getNumDatasets();
        List< ? extends SourceAndConverter< ? > > sourcesAndConverters = imageData.getSourcesAndConverters();
        assertEquals( numDatasets, 5 ); // 5 channels
    }

    @Test
    public void openLabelsOMEZarr2FromS3()
    {
        System.out.println( "openLabelsOMEZarr2FromS3" );

        PyramidalZarrJavaImageData< ? > imageData = new PyramidalZarrJavaImageData<>( "https://cba.buckets.embl.de/i2k-2020/platy-raw.ome.zarr/labels/cells" );
        int numDatasets = imageData.getNumDatasets();
        List< ? extends SourceAndConverter< ? > > sourcesAndConverters = imageData.getSourcesAndConverters();
        assertEquals( 1, numDatasets); // labels only
        RandomAccessibleInterval< ? > source = imageData.getSourcePair( 0 ).getA().getSource( 0, 0 );
        long[] maxAsLongArray = source.maxAsLongArray();
        Object pixelValue = source.getAt( 0, 0, 0 );
        System.out.println( "maxAsLongArray: " + Arrays.toString( maxAsLongArray ) );
        System.out.println();

        //BdvFunctions.show( sourcesAndConverters.get( 0 ) );
    }

    @Test
    @Tag( "integration" )
    public void openHitt2tOMEZarrWithDefaultAwsCredentialsChain()
    {
        boolean credentialsAvailable = false;
        try ( DefaultCredentialsProvider provider = DefaultCredentialsProvider.create() )
        {
            provider.resolveCredentials();
            credentialsAvailable = true;
        }
        catch ( Exception ignored )
        {
        }

        Assumptions.assumeTrue(
                credentialsAvailable,
                "Skipping: AWS SDK default credentials chain did not resolve credentials."
        );

        final PyramidalZarrJavaImageData< ? > imageData = new PyramidalZarrJavaImageData<>(
                "https://hitt2t.buckets.embl.de/hitt2t/20251209/mm_Ki5_FFPE_20251209_S1/LM/r0_Mm_Ki5_FFPE_20251209_S1_slide19_DAPI.zarr"
        );

        assertNotNull( imageData.getSourcePair( 0 ).getB().getVoxelDimensions() );
    }

}