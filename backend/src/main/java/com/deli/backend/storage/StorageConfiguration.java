package com.deli.backend.storage;

import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import com.azure.core.http.jdk.httpclient.JdkHttpClientBuilder;
import com.azure.identity.DefaultAzureCredentialBuilder;
import com.azure.storage.blob.BlobServiceClient;
import com.azure.storage.blob.BlobServiceClientBuilder;

@Configuration
@EnableConfigurationProperties({ StorageProperties.class, ImageProperties.class })
public class StorageConfiguration {

    /**
     * Azurite (dev/test) connects with its connection string. Everywhere else the client uses
     * {@code DefaultAzureCredential}: the container app's managed identity in prod (set
     * {@code AZURE_CLIENT_ID} for a user-assigned identity), or {@code az login} on a laptop. It
     * needs "Storage Blob Data Contributor" on the account (data access and user delegation keys).
     */
    @Bean
    BlobServiceClient blobServiceClient(StorageProperties properties) {
        BlobServiceClientBuilder builder = new BlobServiceClientBuilder()
                .httpClient(new JdkHttpClientBuilder().build());
        if (properties.usesConnectionString()) {
            builder.connectionString(properties.connectionString());
        } else {
            builder.endpoint(properties.endpointBase()).credential(new DefaultAzureCredentialBuilder().build());
        }
        return builder.buildClient();
    }
}
