package org.embl.mobie.io.imagedata;

import loci.common.DebugTools;
import bdv.cache.SharedQueue;
import bdv.tools.brightness.ConverterSetup;
import bdv.util.BdvOptions;
import bdv.viewer.Source;
import bdv.viewer.SourceAndConverter;
import loci.common.DebugTools;
import net.imglib2.Volatile;
import net.imglib2.type.NativeType;
import net.imglib2.type.numeric.NumericType;
import net.imglib2.util.Pair;
import net.imglib2.util.ValuePair;
import ome.zarr.fiji.bdv.PyramidalBdv;
import ome.zarr.fiji.read.OmeZarr;
import ome.zarr.imglib2.PyramidBackend;
import ome.zarr.imglib2.PyramidContents;
import ome.zarr.zarrjava.ZarrJavaPyramidBackend;
import org.embl.mobie.io.ContextProvider;
import org.embl.mobie.io.ImageDataOpener;
import org.embl.mobie.io.util.IOHelper;
import org.janelia.saalfeldlab.n5.universe.metadata.canonical.CanonicalDatasetMetadata;

import java.net.URI;
import java.util.ArrayList;
import java.util.List;

public class PyramidalZarrJavaImageData< T extends NumericType< T > & NativeType< T > > extends AbstractImageData< T >
{
    private final String uri;
    private final SharedQueue sharedQueue;
    private final String[] s3AccessAndSecretKey;
    private boolean isOpen;
    private List< ? extends SourceAndConverter< ? > > sourcesAndConverters;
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

    public PyramidalZarrJavaImageData( String uri )
    {
        this.uri = uri;
        this.sharedQueue = new SharedQueue( 1 );
        this.s3AccessAndSecretKey = null;
    }

    public PyramidalZarrJavaImageData( String uri, String[] s3AccessAndSecretKey )
    {
        this.uri = uri;
        this.sharedQueue = new SharedQueue( 1 );
        this.s3AccessAndSecretKey = s3AccessAndSecretKey;
    }

    public PyramidalZarrJavaImageData( String uri, SharedQueue sharedQueue )
    {
        this.uri = uri;
        this.sharedQueue = sharedQueue;
        this.s3AccessAndSecretKey = null;
    }

    public PyramidalZarrJavaImageData( String uri, SharedQueue sharedQueue, String[] s3AccessAndSecretKey )
    {
        this.uri = uri;
        this.sharedQueue = sharedQueue;
        this.s3AccessAndSecretKey = s3AccessAndSecretKey;
    }

    @Override
    public Pair< Source< T >, Source< ? extends Volatile< T > > > getSourcePair( int datasetIndex )
    {
        if ( !isOpen ) open();

        SourceAndConverter< ? > sourceAndConverter = sourcesAndConverters.get( datasetIndex );

        Source< ? > source = sourceAndConverter.getSpimSource();
        Source< ? extends Volatile< ? > > vSource = sourceAndConverter.asVolatile().getSpimSource();

        Pair< Source< T >, Source< ? extends Volatile< T > > > sourcePair =
                new ValuePair(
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

        return metadata.get( datasetIndex );
    }

    @Override
    public String getName( int datasetIndex )
    {
        if ( !isOpen ) open();

        return super.getName( datasetIndex );
    }

    public List< ? extends SourceAndConverter< ? > > getSourcesAndConverters()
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
            openOmeZarr();
        }
        catch ( LinkageError e )
        {
            ImageDataOpener.showOmeZarrReaderUnavailable( e );
            throw new RuntimeException( "Could not open " + uri + ": OME-Zarr reader unavailable", e );
        }

        isOpen = true;
    }

    private void openOmeZarr()
    {
        // choose backend see also https://forum.image.sc/t/shipping-n5-in-fiji-latest-and-fiji-stable-how-to-ship-one-plugin-for-both/122290/12
        PyramidBackend backendZarrJava = new ZarrJavaPyramidBackend();

        URI inputUri = IOHelper.stringToUri( uri );
        OmeZarr reader = new OmeZarr( inputUri, ContextProvider.getContext(), backendZarrJava );

        PyramidContents< ? > pyramidContents = reader.readContents();

        PyramidalBdv< ? > pyramidalBdv = new PyramidalBdv<>( ContextProvider.getContext(), pyramidContents, sharedQueue );

        sourcesAndConverters = pyramidalBdv.asSources();
        datasetNames.addAll( OmeroMetadata.channelNames( uri, pyramidContents, sourcesAndConverters.size() ) );
        metadata.addAll( OmeroMetadata.channelMetadata( uri, pyramidContents, sourcesAndConverters ) );
    }
}
