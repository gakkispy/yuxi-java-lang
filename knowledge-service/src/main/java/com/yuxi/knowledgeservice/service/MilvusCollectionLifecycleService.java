package com.yuxi.knowledgeservice.service;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.concurrent.TimeUnit;

import org.springframework.stereotype.Service;

import com.yuxi.common.exception.BusinessException;
import com.yuxi.common.exception.ErrorCode;
import com.yuxi.knowledgeservice.config.KnowledgeMilvusConfig;

import io.milvus.client.MilvusServiceClient;
import io.milvus.grpc.DataType;
import io.milvus.param.ConnectParam;
import io.milvus.param.IndexType;
import io.milvus.param.MetricType;
import io.milvus.param.R;
import io.milvus.param.collection.CreateCollectionParam;
import io.milvus.param.collection.CreateDatabaseParam;
import io.milvus.param.collection.DropCollectionParam;
import io.milvus.param.collection.FieldType;
import io.milvus.param.collection.HasCollectionParam;
import io.milvus.param.collection.LoadCollectionParam;
import io.milvus.param.index.CreateIndexParam;
import jakarta.annotation.PostConstruct;
import jakarta.annotation.PreDestroy;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;

@Slf4j
@Service
@RequiredArgsConstructor
public class MilvusCollectionLifecycleService {

    private final KnowledgeMilvusConfig milvusConfig;
    private MilvusServiceClient milvusClient;

    @PostConstruct
    public void init() {
        if (!milvusConfig.isEnabled()) {
            log.warn("Milvus lifecycle is disabled by configuration");
            return;
        }

        try {
            ConnectParam connectParam = ConnectParam.newBuilder()
                .withUri(milvusConfig.getUri())
                .withToken(milvusConfig.getToken())
                .withConnectTimeout(milvusConfig.getConnectTimeoutMs(), TimeUnit.MILLISECONDS)
                .build();

            milvusClient = new MilvusServiceClient(connectParam);
            log.info("Knowledge Milvus lifecycle initialized: uri={}, database={}",
                milvusConfig.getUri(), milvusConfig.getDatabase());
        } catch (Exception exception) {
            throw new BusinessException(ErrorCode.SYSTEM_ERROR,
                "Failed to initialize Milvus client: " + exception.getMessage());
        }
    }

    @PreDestroy
    public void cleanup() {
        if (milvusClient == null) {
            return;
        }

        try {
            milvusClient.close();
        } catch (Exception exception) {
            log.warn("Failed to close Milvus client cleanly: {}", exception.getMessage());
        }
    }

    public void ensureCollection(String dbId) {
        if (!milvusConfig.isEnabled()) {
            return;
        }

        try {
            ensureDatabaseExists();
            String collectionName = toCollectionName(dbId);

            if (hasCollection(collectionName)) {
                return;
            }

            createCollection(collectionName, dbId);
            createEmbeddingIndex(collectionName);
            loadCollection(collectionName);

            log.info("Milvus collection prepared: dbId={}, collection={}", dbId, collectionName);
        } catch (BusinessException exception) {
            throw exception;
        } catch (Exception exception) {
            throw new BusinessException(ErrorCode.SYSTEM_ERROR,
                "Failed to prepare Milvus collection: " + exception.getMessage());
        }
    }

    public void dropCollection(String dbId) {
        if (!milvusConfig.isEnabled()) {
            return;
        }

        try {
            ensureDatabaseExists();
            String collectionName = toCollectionName(dbId);

            if (!hasCollection(collectionName)) {
                return;
            }

            DropCollectionParam dropCollectionParam = DropCollectionParam.newBuilder()
                .withDatabaseName(milvusConfig.getDatabase())
                .withCollectionName(collectionName)
                .build();
            R<?> dropResult = milvusClient.dropCollection(dropCollectionParam);
            validateMilvusResult(dropResult, "drop collection " + collectionName);

            log.info("Milvus collection dropped: dbId={}, collection={}", dbId, collectionName);
        } catch (BusinessException exception) {
            throw exception;
        } catch (Exception exception) {
            throw new BusinessException(ErrorCode.SYSTEM_ERROR,
                "Failed to drop Milvus collection: " + exception.getMessage());
        }
    }

    private void createCollection(String collectionName, String dbId) {
        List<FieldType> fieldTypes = new ArrayList<>();
        fieldTypes.add(FieldType.newBuilder()
            .withName("id")
            .withDataType(DataType.VarChar)
            .withPrimaryKey(true)
            .withAutoID(false)
            .withMaxLength(100)
            .build());
        fieldTypes.add(FieldType.newBuilder()
            .withName("content")
            .withDataType(DataType.VarChar)
            .withMaxLength(65535)
            .build());
        fieldTypes.add(FieldType.newBuilder()
            .withName("source")
            .withDataType(DataType.VarChar)
            .withMaxLength(500)
            .build());
        fieldTypes.add(FieldType.newBuilder()
            .withName("chunk_id")
            .withDataType(DataType.VarChar)
            .withMaxLength(100)
            .build());
        fieldTypes.add(FieldType.newBuilder()
            .withName("file_id")
            .withDataType(DataType.VarChar)
            .withMaxLength(100)
            .build());
        fieldTypes.add(FieldType.newBuilder()
            .withName("chunk_index")
            .withDataType(DataType.Int64)
            .build());
        fieldTypes.add(FieldType.newBuilder()
            .withName("embedding")
            .withDataType(DataType.FloatVector)
            .withDimension(milvusConfig.getEmbeddingDimension())
            .build());

        CreateCollectionParam createCollectionParam = CreateCollectionParam.newBuilder()
            .withDatabaseName(milvusConfig.getDatabase())
            .withCollectionName(collectionName)
            .withDescription("Knowledge base collection for " + dbId)
            .withFieldTypes(fieldTypes)
            .build();

        R<?> createResult = milvusClient.createCollection(createCollectionParam);
        validateMilvusResult(createResult, "create collection " + collectionName);
    }

    private void createEmbeddingIndex(String collectionName) {
        String extraParam = String.format(Locale.ROOT, "{\"nlist\":%d}", milvusConfig.getIndexNlist());

        CreateIndexParam createIndexParam = CreateIndexParam.newBuilder()
            .withDatabaseName(milvusConfig.getDatabase())
            .withCollectionName(collectionName)
            .withFieldName("embedding")
            .withIndexName("idx_embedding")
            .withIndexType(IndexType.valueOf(milvusConfig.getIndexType()))
            .withMetricType(MetricType.valueOf(milvusConfig.getMetricType()))
            .withExtraParam(extraParam)
            .build();

        R<?> indexResult = milvusClient.createIndex(createIndexParam);
        validateMilvusResult(indexResult, "create index for collection " + collectionName);
    }

    private void loadCollection(String collectionName) {
        LoadCollectionParam loadCollectionParam = LoadCollectionParam.newBuilder()
            .withDatabaseName(milvusConfig.getDatabase())
            .withCollectionName(collectionName)
            .withSyncLoad(Boolean.TRUE)
            .build();

        R<?> loadResult = milvusClient.loadCollection(loadCollectionParam);
        validateMilvusResult(loadResult, "load collection " + collectionName);
    }

    private boolean hasCollection(String collectionName) {
        HasCollectionParam hasCollectionParam = HasCollectionParam.newBuilder()
            .withDatabaseName(milvusConfig.getDatabase())
            .withCollectionName(collectionName)
            .build();
        R<Boolean> hasResult = milvusClient.hasCollection(hasCollectionParam);

        if (hasResult.getStatus() != 0) {
            throw new BusinessException(ErrorCode.SYSTEM_ERROR,
                "Failed to check Milvus collection: " + hasResult.getMessage());
        }

        return Boolean.TRUE.equals(hasResult.getData());
    }

    private String toCollectionName(String dbId) {
        return "kb_" + dbId.replace('-', '_');
    }

    private void ensureDatabaseExists() {
        R<io.milvus.grpc.ListDatabasesResponse> listResult = milvusClient.listDatabases();
        if (listResult.getStatus() != 0 || listResult.getData() == null) {
            throw new BusinessException(ErrorCode.SYSTEM_ERROR,
                "Failed to list Milvus databases: " + listResult.getMessage());
        }

        List<String> databases = listResult.getData().getDbNamesList();
        if (databases.contains(milvusConfig.getDatabase())) {
            return;
        }

        CreateDatabaseParam createDatabaseParam = CreateDatabaseParam.newBuilder()
            .withDatabaseName(milvusConfig.getDatabase())
            .build();
        R<?> createDbResult = milvusClient.createDatabase(createDatabaseParam);
        validateMilvusResult(createDbResult, "create database " + milvusConfig.getDatabase());

        log.info("Milvus database created: {}", milvusConfig.getDatabase());
    }

    private void validateMilvusResult(R<?> result, String operation) {
        if (result.getStatus() != 0) {
            throw new BusinessException(ErrorCode.SYSTEM_ERROR,
                "Milvus " + operation + " failed: " + result.getMessage());
        }
    }
}