package org.embl.mobie.io.imagedata;

import loci.common.DebugTools;
import bdv.cache.SharedQueue;
import bdv.tools.brightness.ConverterSetup;
import bdv.util.BdvOptions;
import bdv.viewer.Source;
import bdv.viewer.SourceAndConverter;
import ij.IJ;
import loci.common.DebugTools;
import org.janelia.saalfeldlab.n5.universe.metadata.ome.ngff.OmeNgffMetadata;
import software.amazon.awssdk.auth.credentials.AwsBasicCredentials;
import software.amazon.awssdk.auth.credentials.StaticCredentialsProvider;
import software.amazon.awssdk.regions.Region;
import com.google.gson.Gson;
import com.google.gson.reflect.TypeToken;
import net.imglib2.Volatile;
import net.imglib2.type.NativeType;
import net.imglib2.type.numeric.NumericType;
import net.imglib2.util.Pair;
import net.imglib2.util.ValuePair;
import org.embl.mobie.io.ngff.Labels;
import org.embl.mobie.io.util.IOHelper;
import org.janelia.saalfeldlab.n5.N5Reader;
import org.janelia.saalfeldlab.n5.N5URI;
import org.janelia.saalfeldlab.n5.bdv.N5Viewer;
import org.janelia.saalfeldlab.n5.ui.DataSelection;
import org.janelia.saalfeldlab.n5.universe.N5Factory;
import org.janelia.saalfeldlab.n5.universe.N5MetadataUtils;
import org.janelia.saalfeldlab.n5.universe.StorageFormat;
import org.janelia.saalfeldlab.n5.universe.metadata.IntColorMetadata;
import org.janelia.saalfeldlab.n5.universe.metadata.N5Metadata;
import org.janelia.saalfeldlab.n5.universe.metadata.canonical.CanonicalDatasetMetadata;

import java.io.IOException;
import java.net.URI;
import java.net.URISyntaxException;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

public class N5ImageData< T extends NumericType< T > & NativeType< T > > extends AbstractImageData< T >
{
    private final String uri;
    private final SharedQueue sharedQueue;
    private final String[] s3AccessAndSecretKey;
    private boolean isOpen;
    private List< SourceAndConverter< T > > sourcesAndConverters;
    private int numTimePoints;
    private List< ConverterSetup > converterSetups;
    private final List< String > datasetPaths = new ArrayList<>();
    private final BdvOptions bdvOptions = BdvOptions.options();

    static {

        // Disable Bio-Formats logging
        DebugTools.setRootLevel( "OFF" );

        // Needed for NetApp EMBL S3 Store
        System.setProperty(
                "com.amazonaws.services.s3.disableGetObjectMD5Validation",
                "true"
        );
    }

    public N5ImageData( String uri )
    {
        this.uri = uri;
        this.sharedQueue = new SharedQueue( 1 );
        this.s3AccessAndSecretKey = null;
    }

    public N5ImageData( String uri, String[] s3AccessAndSecretKey )
    {
        this.uri = uri;
        this.sharedQueue = new SharedQueue( 1 );
        this.s3AccessAndSecretKey = s3AccessAndSecretKey;
    }

    public N5ImageData( String uri, SharedQueue sharedQueue )
    {
        this.uri = uri;
        this.sharedQueue = sharedQueue;
        this.s3AccessAndSecretKey = null;
    }

    public N5ImageData( String uri, SharedQueue sharedQueue, String[] s3AccessAndSecretKey )
    {
        this.uri = uri;
        this.sharedQueue = sharedQueue;
        this.s3AccessAndSecretKey = s3AccessAndSecretKey;
    }

    @Override
    public Pair< Source< T >, Source< ? extends Volatile< T > > > getSourcePair( int datasetIndex )
    {
        if ( !isOpen ) open();

        SourceAndConverter< T > sourceAndConverter = sourcesAndConverters.get( datasetIndex );

        Source< T > source = sourceAndConverter.getSpimSource();
        Source< ? extends Volatile< T > > vSource = sourceAndConverter.asVolatile().getSpimSource();

        Pair< Source< T >, Source< ? extends Volatile< T > > > sourcePair =
                new ValuePair<>(
                        source,
                        vSource );

        return sourcePair;
    }

    @Override
    public int getNumDatasets()
    {
        if ( !isOpen ) open();

        return sourcesAndConverters.size();
    }

    @Override
    public CanonicalDatasetMetadata getMetadata( int datasetIndex )
    {
        if ( !isOpen ) open();

        ConverterSetup converterSetup = converterSetups.get( datasetIndex );

        IntColorMetadata colorMetadata = new IntColorMetadata( converterSetup.getColor().get() );

        return new CanonicalDatasetMetadata(
                uri,
                null,
                converterSetup.getDisplayRangeMin(),
                converterSetup.getDisplayRangeMax(),
                colorMetadata
        );
    }

    public List< SourceAndConverter< T > > getSourcesAndConverters()
    {
        if ( !isOpen ) open();

        return sourcesAndConverters;
    }

    public int getNumTimepoints()
    {
        if ( !isOpen ) open();

        return numTimePoints;
    }

    public String getPath( int datasetIndex )
    {
        return datasetPaths.get( datasetIndex );
    }

    public BdvOptions getBdvOptions()
    {
        if ( ! isOpen ) open();

        return bdvOptions;
    }

    private synchronized void open()
    {
        if ( isOpen ) return;

        try
        {
            N5URI n5URI = new N5URI( uri );
            String containerPath = n5URI.getContainerPath();
            String datasetRootName = IOHelper.getFileName( uri );

            N5Factory n5Factory = new N5Factory();
            final URI endpointOverride = s3EndpointFromHttpUri( uri );

            if ( endpointOverride != null )
            {
                // Allow AWS SDK default provider chain (env/profile/instance role) when no explicit keys are passed.
                n5Factory = n5Factory.s3UseCredentials().s3Configuration( builder -> {
                    if ( s3AccessAndSecretKey != null )
                    {
                        builder.credentialsProvider(
                                StaticCredentialsProvider.create(
                                        AwsBasicCredentials.create( s3AccessAndSecretKey[ 0 ], s3AccessAndSecretKey[ 1 ] ) ) );
                    }

                    // For custom S3 endpoints like https://*.buckets.embl.de/<bucket>/... .
                    builder.endpointOverride( endpointOverride );
                    builder.forcePathStyle( true );
                    builder.region( Region.US_EAST_1 );
                } );
            }
            else if ( s3AccessAndSecretKey != null )
            {
                n5Factory = n5Factory.s3Configuration( builder -> builder.credentialsProvider(
                        StaticCredentialsProvider.create(
                                AwsBasicCredentials.create( s3AccessAndSecretKey[ 0 ], s3AccessAndSecretKey[ 1 ] ) ) ) );
            }

            N5Reader n5 = openReaderWithS3Fallback( n5Factory, containerPath, uri );
            String rootGroup = n5URI.getGroupPath() != null ? n5URI.getGroupPath() : "/";
            List< N5Metadata > metadataList = new ArrayList<>();
            N5Metadata rootMetadata = N5MetadataUtils.parseMetadata( n5, rootGroup );

            if ( rootMetadata == null )
                throw new RuntimeException("No image found at: " + uri);

            metadataList.add( rootMetadata );

            if ( rootMetadata instanceof OmeNgffMetadata )
            {
                // Look for OME-Zarr labels
                try
                {
                    String labelsPath = IOHelper.combinePath( uri, "labels", ".zattrs" );
                    String labelsJson = IOHelper.read( labelsPath );
                    Gson gson = new Gson();
                    Labels labels = gson.fromJson( labelsJson, new TypeToken< Labels >() {}.getType() );
                    for ( String aLabels : labels.labels )
                    {
                        String labelGroup = "labels/" + aLabels;
                        metadataList.add( N5MetadataUtils.parseMetadata( n5, labelGroup, false ) );
                    }
                }
                catch ( Exception e )
                {
                    // no labels found
                }
            }

            converterSetups = new ArrayList<>();
            sourcesAndConverters = new ArrayList<>();

            for ( N5Metadata metadata : metadataList )
            {
                final DataSelection selection =
                        new DataSelection( n5, Collections.singletonList( metadata ) );

                int numAlreadyOpenedDatasets = sourcesAndConverters.size();

                numTimePoints = Math.max( numTimePoints,
                    N5Viewer.buildN5Sources(
                        n5,
                        selection,
                        sharedQueue,
                        converterSetups,
                        sourcesAndConverters, // TODO: check their names
                        bdvOptions ) );

                int numChannels = sourcesAndConverters.size() - numAlreadyOpenedDatasets;

                String datasetName = metadata.getName().isEmpty() ?
                        datasetRootName :
                        IOHelper.combinePath( datasetRootName,  metadata.getPath() ); //path.replaceAll( "[/\\\\]", "_" );

                if ( numChannels > 1 )
                {
                    for ( int channelIndex = 0; channelIndex < numChannels; channelIndex++ )
                    {
                        datasetNames.add( IOHelper.appendChannelPostfix( datasetName, channelIndex ) );
                        datasetPaths.add( metadata.getPath() );
                    }
                }
                else
                {
                    datasetNames.add( datasetName  );
                    datasetPaths.add( metadata.getPath() );
                }
            }

            if ( sourcesAndConverters.isEmpty() )
                throw new IOException( "N5ImageData: No datasets found." );

        }
        catch ( LinkageError e )
        {
            if ( isLikelyFijiDependencyMismatch( e ) )
                showFijiCompatibilityMessage( e );
            else
                showOpenErrorMessage( uri, e );

            throw new RuntimeException( "N5ImageData: Error opening " + uri, e );
        }
        catch ( Exception e )
        {
            if ( isLikelyFijiDependencyMismatch( e ) )
                showFijiCompatibilityMessage( e );
            else
                showOpenErrorMessage( uri, e );

            throw new RuntimeException( "N5ImageData: Error opening " + uri, e );
        }

        isOpen = true;
    }

    private N5Reader openReaderWithS3Fallback( N5Factory n5Factory, String containerPath, String sourceUri ) throws IOException
    {
        try
        {
            return openReaderWithLegacyZarrFallback( n5Factory, containerPath );
        }
        catch ( Exception firstException )
        {
            final String s3Path = toS3UriFromHttpPath( sourceUri );
            if ( s3Path == null )
                throw firstException;

            try
            {
                return openReaderWithLegacyZarrFallback( n5Factory, s3Path );
            }
            catch ( Exception secondException )
            {
                secondException.addSuppressed( firstException );
                throw secondException;
            }
        }
    }

    private N5Reader openReaderWithLegacyZarrFallback( N5Factory n5Factory, String path ) throws IOException
    {
        try
        {
            return n5Factory.openReader( path );
        }
        catch ( Exception firstException )
        {
            if ( !isLikelyLegacyOmeZarr403OnZarrJson( path, firstException ) )
                throw firstException;

            try
            {
                // Legacy OME-Zarr (v0.4/v0.1) stores metadata in .zattrs/.zgroup, not zarr.json.
                return n5Factory.openReader( StorageFormat.ZARR2, path );
            }
            catch ( Exception secondException )
            {
                secondException.addSuppressed( firstException );
                throw secondException;
            }
        }
    }

    private boolean isLikelyLegacyOmeZarr403OnZarrJson( String path, Throwable throwable )
    {
        if ( path == null || !path.toLowerCase().contains( ".zarr" ) )
            return false;

        final String message = innermostMessage( throwable ).toLowerCase();
        return message.contains( "zarr.json" )
                && ( message.contains( "403" ) || message.contains( "forbidden" ) || message.contains( "access denied" ) );
    }

    private String toS3UriFromHttpPath( String path )
    {

        final URI parsedUri;
        try
        {
            parsedUri = new URI( path );
        }
        catch ( URISyntaxException ignored )
        {
            return null;
        }

        if ( parsedUri.getScheme() == null
                || !( "http".equalsIgnoreCase( parsedUri.getScheme() ) || "https".equalsIgnoreCase( parsedUri.getScheme() ) ) )
            return null;

        final String rawPath = parsedUri.getPath();
        if ( rawPath == null || rawPath.length() <= 1 )
            return null;

        final String pathWithoutLeadingSlash = rawPath.startsWith( "/" ) ? rawPath.substring( 1 ) : rawPath;
        final int slashIndex = pathWithoutLeadingSlash.indexOf( '/' );
        if ( slashIndex < 0 )
            return null;

        final String bucket = pathWithoutLeadingSlash.substring( 0, slashIndex );
        final String objectPath = pathWithoutLeadingSlash.substring( slashIndex + 1 );
        if ( bucket.isEmpty() || objectPath.isEmpty() )
            return null;

        return "s3://" + bucket + "/" + objectPath;
    }

    private URI s3EndpointFromHttpUri( String path )
    {
        if ( toS3UriFromHttpPath( path ) == null )
            return null;

        try
        {
            final URI parsedUri = new URI( path );
            return new URI( parsedUri.getScheme(), null, parsedUri.getHost(), parsedUri.getPort(), null, null, null );
        }
        catch ( URISyntaxException ignored )
        {
            return null;
        }
    }

    private static boolean isLikelyFijiDependencyMismatch( Throwable throwable )
    {
        Throwable current = throwable;
        int depth = 0;
        while ( current != null && depth < 12 )
        {
            if ( current instanceof NoSuchMethodError
                    || current instanceof NoClassDefFoundError
                    || current instanceof ClassNotFoundException
                    || current instanceof IncompatibleClassChangeError
                    || current instanceof UnsupportedClassVersionError )
                return true;

            final String message = current.getMessage() != null ? current.getMessage() : "";
            if ( message.contains( "org.janelia.saalfeldlab.n5" )
                    || message.contains( "ome.ngff" )
                    || message.contains( "OmeNgffMetadata" ) )
                return true;

            current = current.getCause();
            depth++;
        }

        return false;
    }

    private static void showOpenErrorMessage( String uri, Throwable throwable )
    {
        final String title = "MoBIE IO Error";
        final String message = "Could not open " + uri + ":\n" + innermostMessage( throwable );

        try
        {
            IJ.showMessage( title, message );
        }
        catch ( Throwable ignored )
        {
            System.err.println( title + ": " + message );
        }
    }

    /**
     * The message of the innermost cause, which usually names what actually went wrong,
     * e.g. "Error checking existence: https://.../zarr.json( Forbidden)(403)".
     */
    private static String innermostMessage( Throwable throwable )
    {
        Throwable current = throwable;
        int depth = 0;
        while ( current.getCause() != null && depth < 12 )
        {
            current = current.getCause();
            depth++;
        }

        return current.getMessage() != null ? current.getMessage() : current.getClass().getSimpleName();
    }

    private static void showFijiCompatibilityMessage( Throwable throwable )
    {
        final String title = "MoBIE IO Compatibility Issue";
        final String message = "Could not open this dataset because your Fiji may be using older N5 dependencies.\n\n"
                + "Please visit https://fiji.sc/ and download a new Fiji choosing: Distribution: Latest.\n"
                + "After downloading you have to restart Fiji and add the MoBIE update site via Help > Update"
                + "Error: " + throwable.getClass().getSimpleName();

        try
        {
            IJ.showMessage( title, message );
        }
        catch ( Throwable ignored )
        {
            System.err.println( title + ": " + message );
        }
    }
}
