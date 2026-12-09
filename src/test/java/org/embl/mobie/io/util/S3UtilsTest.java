package org.embl.mobie.io.util;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;

class S3UtilsTest
{
    @Test
    void parsesCustomBucketsEndpoint()
    {
        final String uri = "https://hitt2t.buckets.embl.de/hitt2t/20260621/Mm_Em_MC_L5_E5_20260608/LM/r0_Mm_MC_L5E5_20260608_slide4_6_DAPI.zarr/.zattrs";

        assertEquals( "https://hitt2t.buckets.embl.de", S3Utils.getEndpoint( uri ) );
        assertArrayEquals(
                new String[]{ "hitt2t", "20260621/Mm_Em_MC_L5_E5_20260608/LM/r0_Mm_MC_L5E5_20260608_slide4_6_DAPI.zarr/.zattrs" },
                S3Utils.getBucketAndObject( uri ) );
    }

    @Test
    void parsesS3SchemeUri()
    {
        final String uri = "s3://my-bucket/path/to/data.zarr/.zattrs";

        assertNull( S3Utils.getEndpoint( uri ) );
        assertArrayEquals( new String[]{ "my-bucket", "path/to/data.zarr/.zattrs" }, S3Utils.getBucketAndObject( uri ) );
    }

    @Test
    void parsesExistingEmblBucketPathStyle()
    {
        final String uri = "https://cba.buckets.embl.de/i2k-2020/platy-raw.ome.zarr/.zattrs";

        assertEquals( "https://cba.buckets.embl.de", S3Utils.getEndpoint( uri ) );
        assertArrayEquals(
                new String[]{ "i2k-2020", "platy-raw.ome.zarr/.zattrs" },
                S3Utils.getBucketAndObject( uri ) );
    }

    @Test
    void ioHelperClassifiesCustomBucketsHostAsS3()
    {
        final String uriWithoutZarrSuffix = "https://hitt2t.buckets.embl.de/hitt2t/20260621/chunk/0/0/0";
        final String uriWithZarr = "https://hitt2t.buckets.embl.de/hitt2t/20260621/sample.zarr/.zattrs";

        assertEquals( IOHelper.ResourceType.S3, IOHelper.getType( uriWithoutZarrSuffix ) );
        assertEquals( IOHelper.ResourceType.S3, IOHelper.getType( uriWithZarr ) );
    }
}



