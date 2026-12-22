package com.testing.containers.comparison;

import static com.testing.containers.comparison.AwsBackend.uniqueName;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.net.URI;
import java.time.Duration;
import java.util.List;
import java.util.Map;

import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfSystemProperty;

import software.amazon.awssdk.core.ResponseBytes;
import software.amazon.awssdk.core.sync.RequestBody;
import software.amazon.awssdk.services.s3.S3Client;
import software.amazon.awssdk.services.s3.model.BucketVersioningStatus;
import software.amazon.awssdk.services.s3.model.CommonPrefix;
import software.amazon.awssdk.services.s3.model.CompletedPart;
import software.amazon.awssdk.services.s3.model.GetObjectResponse;
import software.amazon.awssdk.services.s3.model.ListObjectsV2Response;
import software.amazon.awssdk.services.s3.model.NoSuchBucketException;
import software.amazon.awssdk.services.s3.model.NoSuchKeyException;
import software.amazon.awssdk.services.s3.model.ObjectIdentifier;
import software.amazon.awssdk.services.s3.model.S3Exception;
import software.amazon.awssdk.services.s3.model.S3Object;
import software.amazon.awssdk.services.s3.model.Tag;
import software.amazon.awssdk.services.s3.model.UploadPartResponse;
import software.amazon.awssdk.services.s3.presigner.model.PresignedGetObjectRequest;

/**
 * The S3 operations a service typically uses: objects with metadata and tags, listings, copies, byte ranges, multipart uploads, versions, presigned
 * addresses and the errors for invalid requests.
 */
@EnabledIfSystemProperty(named = "aws.backend", matches = ".+")
class AwsBackendS3Test {
  private static final int MINIMUM_PART_SIZE = 5 * 1024 * 1024;
  private static S3Client s3;

  @BeforeAll
  static void connect() {
    s3 = AwsBackend.s3();
  }

  private static String createBucket() {
    String bucket = uniqueName("bucket");
    s3.createBucket(request -> request.bucket(bucket));
    return bucket;
  }

  private static List<String> keys(String bucket, String prefix) {
    return s3.listObjectsV2(request -> request.bucket(bucket).prefix(prefix)).contents().stream().map(S3Object::key).sorted().toList();
  }

  private static void put(String bucket, String key, String content) {
    s3.putObject(request -> request.bucket(bucket).key(key), RequestBody.fromString(content));
  }

  private static String read(String bucket, String key) {
    return s3.getObjectAsBytes(request -> request.bucket(bucket).key(key)).asUtf8String();
  }

  @Test
  void s3CopiesObject() {
    String bucket = createBucket();
    put(bucket, "source.txt", "copied");

    s3.copyObject(request -> request.sourceBucket(bucket).sourceKey("source.txt").destinationBucket(bucket).destinationKey("target/copy.txt"));

    assertEquals("copied", read(bucket, "target/copy.txt"));
    assertEquals("copied", read(bucket, "source.txt"));
  }

  @Test
  void s3DeletesObjectsInBatch() {
    String bucket = createBucket();
    for (String key : List.of("one", "two", "three")) {
      put(bucket, key, key);
    }

    List<ObjectIdentifier> toDelete = List.of(ObjectIdentifier.builder().key("one").build(), ObjectIdentifier.builder().key("two").build());
    assertEquals(2, s3.deleteObjects(request -> request.bucket(bucket).delete(delete -> delete.objects(toDelete))).deleted().size());

    assertEquals(List.of("three"), keys(bucket, ""));
  }

  @Test
  void s3KeepsContentTypeAndMetadata() {
    String bucket = createBucket();
    s3.putObject(
        request -> request.bucket(bucket).key("report.json").contentType("application/json").metadata(Map.of("origin", "comparison")),
        RequestBody.fromString("{}"));

    ResponseBytes<GetObjectResponse> object = s3.getObjectAsBytes(request -> request.bucket(bucket).key("report.json"));
    assertEquals("{}", object.asUtf8String());
    assertEquals("application/json", object.response().contentType());
    assertEquals("comparison", s3.headObject(request -> request.bucket(bucket).key("report.json")).metadata().get("origin"));
  }

  @Test
  void s3KeepsObjectTags() {
    String bucket = createBucket();
    put(bucket, "tagged.txt", "tagged");

    s3.putObjectTagging(request -> request
        .bucket(bucket)
        .key("tagged.txt")
        .tagging(tagging -> tagging.tagSet(Tag.builder().key("classification").value("internal").build())));

    List<Tag> tags = s3.getObjectTagging(request -> request.bucket(bucket).key("tagged.txt")).tagSet();
    assertEquals(1, tags.size());
    assertEquals("classification", tags.get(0).key());
    assertEquals("internal", tags.get(0).value());
  }

  @Test
  void s3KeepsVersions() {
    String bucket = createBucket();
    s3.putBucketVersioning(request -> request.bucket(bucket).versioningConfiguration(versioning -> versioning.status(BucketVersioningStatus.ENABLED)));

    String firstVersion = s3.putObject(request -> request.bucket(bucket).key("document.txt"), RequestBody.fromString("first")).versionId();
    String secondVersion = s3.putObject(request -> request.bucket(bucket).key("document.txt"), RequestBody.fromString("second")).versionId();

    assertNotEquals(firstVersion, secondVersion);
    assertEquals("second", read(bucket, "document.txt"));
    assertEquals("first", s3.getObjectAsBytes(request -> request.bucket(bucket).key("document.txt").versionId(firstVersion)).asUtf8String());
    assertEquals(2, s3.listObjectVersions(request -> request.bucket(bucket).prefix("document.txt")).versions().size());
  }

  @Test
  void s3ListsByPrefixAndDelimiter() {
    String bucket = createBucket();
    for (String key : List.of("invoices/2026/a.pdf", "invoices/2026/b.pdf", "orders/c.pdf", "readme.txt")) {
      put(bucket, key, key);
    }

    assertEquals(List.of("invoices/2026/a.pdf", "invoices/2026/b.pdf"), keys(bucket, "invoices/"));

    ListObjectsV2Response topLevel = s3.listObjectsV2(request -> request.bucket(bucket).delimiter("/"));
    assertEquals(List.of("invoices/", "orders/"), topLevel.commonPrefixes().stream().map(CommonPrefix::prefix).sorted().toList());
    assertEquals(List.of("readme.txt"), topLevel.contents().stream().map(S3Object::key).toList());
  }

  @Test
  void s3PaginatesListing() {
    String bucket = createBucket();
    for (int number = 1; number <= 5; number++) {
      put(bucket, "page/" + number, "content");
    }

    ListObjectsV2Response firstPage = s3.listObjectsV2(request -> request.bucket(bucket).prefix("page/").maxKeys(2));
    assertEquals(2, firstPage.contents().size());
    assertTrue(firstPage.isTruncated(), "The first page does not announce more objects");

    ListObjectsV2Response secondPage = s3
        .listObjectsV2(request -> request.bucket(bucket).prefix("page/").maxKeys(2).continuationToken(firstPage.nextContinuationToken()));
    assertEquals(List.of("page/3", "page/4"), secondPage.contents().stream().map(S3Object::key).toList());
    assertEquals(5, s3.listObjectsV2Paginator(request -> request.bucket(bucket).prefix("page/").maxKeys(2)).contents().stream().count());
  }

  @Test
  void s3PutsGetsAndDeletesObject() {
    String bucket = createBucket();
    put(bucket, "greeting.txt", "hello world");

    assertEquals("hello world", read(bucket, "greeting.txt"));
    assertEquals(11L, s3.headObject(request -> request.bucket(bucket).key("greeting.txt")).contentLength());

    s3.deleteObject(request -> request.bucket(bucket).key("greeting.txt"));
    assertThrows(NoSuchKeyException.class, () -> read(bucket, "greeting.txt"));
  }

  @Test
  void s3ReadsByteRange() {
    String bucket = createBucket();
    put(bucket, "range.txt", "hello world");

    assertEquals("hello", s3.getObjectAsBytes(request -> request.bucket(bucket).key("range.txt").range("bytes=0-4")).asUtf8String());
    assertEquals("world", s3.getObjectAsBytes(request -> request.bucket(bucket).key("range.txt").range("bytes=-5")).asUtf8String());
  }

  @Test
  void s3RejectsDeletingBucketWithObjects() {
    String bucket = createBucket();
    put(bucket, "kept.txt", "kept");

    S3Exception rejected = assertThrows(S3Exception.class, () -> s3.deleteBucket(request -> request.bucket(bucket)));

    assertEquals("BucketNotEmpty", rejected.awsErrorDetails().errorCode());
    assertEquals(409, rejected.statusCode());
  }

  @Test
  void s3RejectsMissingBucket() {
    String missing = uniqueName("missing");

    assertThrows(NoSuchBucketException.class, () -> s3.listObjectsV2(request -> request.bucket(missing)));
    assertThrows(NoSuchBucketException.class, () -> put(missing, "key", "content"));
  }

  @Test
  void s3RejectsMissingKey() {
    String bucket = createBucket();

    assertThrows(NoSuchKeyException.class, () -> read(bucket, "missing.txt"));
    assertThrows(NoSuchKeyException.class, () -> s3.headObject(request -> request.bucket(bucket).key("missing.txt")));
  }

  @Test
  void s3ServesPresignedAddress() {
    String bucket = createBucket();
    put(bucket, "shared.txt", "shared content");

    PresignedGetObjectRequest presigned = AwsBackend.s3Presigner().presignGetObject(request -> request
        .signatureDuration(Duration.ofMinutes(5))
        .getObjectRequest(object -> object.bucket(bucket).key("shared.txt")));

    assertEquals("200 shared content", AwsBackend.httpGet(URI.create(presigned.url().toString())));
  }

  @Test
  void s3UploadsInParts() {
    String bucket = createBucket();
    String uploadId = s3.createMultipartUpload(request -> request.bucket(bucket).key("large.bin")).uploadId();
    byte[] firstPart = new byte[MINIMUM_PART_SIZE];
    byte[] secondPart = new byte[1024];

    UploadPartResponse first = s3
        .uploadPart(request -> request.bucket(bucket).key("large.bin").uploadId(uploadId).partNumber(1), RequestBody.fromBytes(firstPart));
    UploadPartResponse second = s3
        .uploadPart(request -> request.bucket(bucket).key("large.bin").uploadId(uploadId).partNumber(2), RequestBody.fromBytes(secondPart));
    s3.completeMultipartUpload(request -> request
        .bucket(bucket)
        .key("large.bin")
        .uploadId(uploadId)
        .multipartUpload(upload -> upload.parts(
            CompletedPart.builder().partNumber(1).eTag(first.eTag()).checksumCRC32(first.checksumCRC32()).build(),
            CompletedPart.builder().partNumber(2).eTag(second.eTag()).checksumCRC32(second.checksumCRC32()).build())));

    assertEquals((long) MINIMUM_PART_SIZE + secondPart.length, s3.headObject(request -> request.bucket(bucket).key("large.bin")).contentLength());
  }
}
