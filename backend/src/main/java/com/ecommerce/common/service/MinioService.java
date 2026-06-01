package com.ecommerce.common.service;

import com.ecommerce.common.config.MinioConfig;
import com.ecommerce.common.exception.BizException;
import io.minio.*;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.web.multipart.MultipartFile;

import java.time.LocalDate;
import java.util.UUID;

@Slf4j
@Service
@RequiredArgsConstructor
public class MinioService {

    private final MinioClient minioClient;
    private final MinioConfig minioConfig;

    public String upload(MultipartFile file, String dir) {
        try {
            String originalFilename = file.getOriginalFilename();
            String extension = originalFilename != null && originalFilename.contains(".")
                    ? originalFilename.substring(originalFilename.lastIndexOf("."))
                    : ".bin";

            String datePath = LocalDate.now().toString().replace("-", "/");
            String objectName = dir + "/" + datePath + "/" + UUID.randomUUID() + extension;

            ensureBucketExists(minioConfig.getBucket());

            minioClient.putObject(PutObjectArgs.builder()
                    .bucket(minioConfig.getBucket())
                    .object(objectName)
                    .stream(file.getInputStream(), file.getSize(), -1)
                    .contentType(file.getContentType())
                    .build());

            log.info("File uploaded: {}", objectName);
            return minioConfig.getEndpoint() + "/" + minioConfig.getBucket() + "/" + objectName;
        } catch (Exception e) {
            log.error("File upload failed", e);
            throw new BizException(500, "File upload failed: " + e.getMessage());
        }
    }

    public void delete(String fileUrl) {
        try {
            if (fileUrl == null || !fileUrl.startsWith(minioConfig.getEndpoint())) {
                return;
            }
            String prefix = minioConfig.getEndpoint() + "/" + minioConfig.getBucket() + "/";
            String objectName = fileUrl.substring(prefix.length());

            minioClient.removeObject(RemoveObjectArgs.builder()
                    .bucket(minioConfig.getBucket())
                    .object(objectName)
                    .build());

            log.info("File deleted: {}", objectName);
        } catch (Exception e) {
            log.error("File delete failed", e);
            throw new BizException(500, "File delete failed: " + e.getMessage());
        }
    }

    private void ensureBucketExists(String bucketName) throws Exception {
        boolean exists = minioClient.bucketExists(BucketExistsArgs.builder()
                .bucket(bucketName).build());
        if (!exists) {
            minioClient.makeBucket(MakeBucketArgs.builder()
                    .bucket(bucketName).build());
            log.info("Created MinIO bucket: {}", bucketName);
        }
    }
}
