package org.embl.mobie.io.imagedata;

import bdv.cache.SharedQueue;
import bdv.viewer.SourceAndConverter;
import mpicbg.spim.data.sequence.VoxelDimensions;
import net.imglib2.RandomAccessibleInterval;
import org.embl.mobie.io.ImageDataFormat;
import org.embl.mobie.io.ImageDataOpener;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.Assumptions;
import org.junit.jupiter.api.Tag;
import software.amazon.awssdk.auth.credentials.DefaultCredentialsProvider;

import java.io.File;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class N5ImageDataTest
{
    @Test
    public void openPlaty()
    {
        System.out.println("openPlaty with N5ImageData");

        long startTime = System.currentTimeMillis();

        N5ImageData< ? > n5ImageData = new N5ImageData<>( "https://cba.buckets.embl.de/i2k-2020/platy-raw.ome.zarr" );
        //N5ImageData< ? > n5ImageData = new N5ImageData<>( "https://bioimaging-01-pub.livingobjects.ebi.ac.uk/phase1test/platy-sbem-6dpf-1-whole-raw-z3.ome.zarr");
        int numDatasets = n5ImageData.getNumDatasets();
        List< ? extends SourceAndConverter< ? > > sourcesAndConverters = n5ImageData.getSourcesAndConverters();
        RandomAccessibleInterval< ? > source = n5ImageData.getSourcePair( 0 ).getA().getSource( 0, 0 );
        Object pixelValue = source.getAt( 0, 0, 0 );
        assertEquals( numDatasets, 2 ); // EM and Labels

        VoxelDimensions voxelDimensions = n5ImageData.getSourcePair( 0 ).getB().getVoxelDimensions();
        assertNotNull( voxelDimensions );
        //BdvFunctions.show( sourcesAndConverters.get( 0 ) );

        long endTime = System.currentTimeMillis();
        System.out.println( "openPlaty took " + ( endTime - startTime ) + " ms" );
    }

    @Test
    public void openOMEZarr3FromS3()
    {
        // https://github.com/mobie/mobie-io/issues/173
        System.out.println("openOMEZarrV5FromS3");

        //N5ImageData< ? > n5ImageData = new N5ImageData<>( "https://livingobjects.ebi.ac.uk/idr/zarr/v0.5/idr0033A/BR00109990_C2.zarr" );
        N5ImageData< ? > n5ImageData = new N5ImageData<>( "https://livingobjects.ebi.ac.uk/idr/zarr/v0.5/idr0033A/BR00109990_C2.zarr/0/");
        int numDatasets = n5ImageData.getNumDatasets();
        List< ? extends SourceAndConverter< ? > > sourcesAndConverters = n5ImageData.getSourcesAndConverters();
        assertEquals( numDatasets, 5 ); // 5 channels
    }

    @Test
    public void openLabelsOMEZarrFromS3()
    {
        System.out.println("openLabelsOMEZarrFromS3");
        N5ImageData< ? > n5ImageData = new N5ImageData<>( "https://cba.buckets.embl.de/i2k-2020/platy-raw.ome.zarr/labels/cells" );
        int numDatasets = n5ImageData.getNumDatasets();
        List< ? extends SourceAndConverter< ? > > sourcesAndConverters = n5ImageData.getSourcesAndConverters();
        assertEquals( numDatasets, 1 ); // Only Labels
        VoxelDimensions voxelDimensions = n5ImageData.getSourcePair( 0 ).getB().getVoxelDimensions();
        assertNotNull( voxelDimensions );
    }

    @Test
    public void openOMEZarrFromEBIS3()
    {
        System.out.println("openOMEZarrFromEBIS3");
        N5ImageData< ? > n5ImageData = new N5ImageData<>( "https://livingobjects.ebi.ac.uk/idr/zarr/v0.4/idr0138A/TimEmbryos-120919/HybCycle_29/MMStack_Pos0.ome.zarr" );
        VoxelDimensions voxelDimensions = n5ImageData.getSourcePair( 0 ).getB().getVoxelDimensions();
        assertNotNull( voxelDimensions );
    }

    @Test
    public void openOMEZarrFromS3WithCredentialsWithN5ImageData()
    {
        System.out.println("openOMEZarrFromS3WithCredentials");
        N5ImageData< ? > n5ImageData = new N5ImageData<>(
                "https://cba.buckets.embl.de/mobie-credentials-test/test/images/ome-zarr/8kmont5.ome.zarr",
                new String[]{
                        "KJ03S425214K7FB4CZ4S",
                        "ghsF57_HZ9bg3Ftu5u_Y8Cm09sPQ_J4K0F6hh0h2"
                });
        VoxelDimensions voxelDimensions = n5ImageData.getSourcePair( 0 ).getB().getVoxelDimensions();
        assertNotNull( voxelDimensions );
    }

    @Test
    public void openOMEZarrFromS3WithCredentialsWithImageDataOpener()
    {
        // This test uses the ImageDataOpener ( instead of directly N5ImageData )
        System.out.println("openOMEZarrFromS3WithCredentialsImageDataOpener");
        ImageDataFormat imageDataFormat = ImageDataFormat.OmeZarrS3;
        imageDataFormat.setS3SecretAndAccessKey(
                new String[]{
                        "KJ03S425214K7FB4CZ4S",
                        "ghsF57_HZ9bg3Ftu5u_Y8Cm09sPQ_J4K0F6hh0h2"
                } );
        ImageData< ? > imageData = ImageDataOpener.open(
                "https://cba.buckets.embl.de/mobie-credentials-test/test/images/ome-zarr/8kmont5.ome.zarr",
                imageDataFormat,
                new SharedQueue( 1 ) );
        VoxelDimensions voxelDimensions = imageData.getSourcePair( 0 ).getB().getVoxelDimensions();
        assertNotNull( voxelDimensions );
    }

    @Test
    public void checkOMEZarrDatasetNames()
    {
        // This test uses the ImageDataOpener ( instead of directly N5ImageData )
        System.out.println("checkOMEZarrDatasetNames");

        ImageData< ? > imageData = ImageDataOpener.open(
                "https://livingobjects.ebi.ac.uk/idr/zarr/v0.4/idr0062A/6001240.zarr",
                ImageDataFormat.N5, // otherwise it will not open all datasets
                new SharedQueue( 1 ) );
        int numDatasets = imageData.getNumDatasets();
        for ( int datasetIndex = 0; datasetIndex < numDatasets; datasetIndex++ )
            System.out.println( imageData.getName( datasetIndex ) );
        assertEquals( 3, imageData.getNumDatasets() );
    }

    @Test
    public void openOMEZarrFromS3WithWrongCredentials()
    {
        System.out.println("openOMEZarrFromS3WithWrongCredentials");

        try
        {
            N5ImageData< ? > n5ImageData = new N5ImageData<>(
                    "https://cba.buckets.embl.de/mobie-credentials-test/test/images/ome-zarr/8kmont5.ome.zarr",
                    new String[]{ "4vJRUoUQZix2x7wPRlSy", "wrongSecretKey" });
            assertNotNull( n5ImageData.getSourcePair( 0 ).getB().getVoxelDimensions() );
            System.out.println("Succeeded incorrectly; this should fail.");
            fail();
        }
        catch ( Exception e )
        {
            System.out.println("Failed correctly due to wrong credentials.");
            assertTrue( true );
        }
    }

    @Test
    public void openLocalOMEZarr()
    {
        System.out.println("openLocalOMEZarr");

        String path = new File( "src/test/resources/images/blobs.ome.zarr" ).toString();
        try
        {
            N5ImageData< ? > n5ImageData = new N5ImageData<>( path );
            assertNotNull( n5ImageData.getSourcePair( 0 ).getB().getVoxelDimensions() );
        }
        catch ( Exception e )
        {
            throw new RuntimeException( e );
        }
    }

    @Test
    public void openLocalOMEZarrWithSpaces()
    {
        // Checks whether space characters in the path are tolerated

        System.out.println("openLocalOMEZarrWithSpaces");

        String path = new File( "src/test/resources/images/blobs space.ome.zarr" ).toString();
        try
        {
            N5ImageData< ? > n5ImageData = new N5ImageData<>( path );
            assertNotNull( n5ImageData.getSourcePair( 0 ).getB().getVoxelDimensions() );
        }
        catch ( Exception e )
        {
            throw new RuntimeException( e );
        }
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

        final N5ImageData< ? > n5ImageData = new N5ImageData<>(
                "https://hitt2t.buckets.embl.de/hitt2t/20251209/mm_Ki5_FFPE_20251209_S1/LM/r0_Mm_Ki5_FFPE_20251209_S1_slide19_DAPI.zarr"
        );

        assertNotNull( n5ImageData.getSourcePair( 0 ).getB().getVoxelDimensions() );
    }

    public static void main( String[] args )
    {
        new N5ImageDataTest().openOMEZarr3FromS3();
//        ExecutorService exec = Executors.newCachedThreadPool();
//        exec.submit(() -> {new N5ImageDataTest().openOMEZarrFromS3();});
//        exec.submit(() -> {new N5ImageDataTest().openOMEZarrFromEBIS3();});
//        exec.submit(() -> {new N5ImageDataTest().openOMEZarrFromS3WithWrongCredentials();});
//        exec.submit(() -> {new N5ImageDataTest().openOMEZarrV5FromS3();});
    }
}