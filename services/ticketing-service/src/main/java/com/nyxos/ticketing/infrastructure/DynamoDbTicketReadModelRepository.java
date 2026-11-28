package com.nyxos.ticketing.infrastructure;

import com.nyxos.ticketing.domain.TicketReadModelRepository;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Repository;
import software.amazon.awssdk.regions.Region;
import software.amazon.awssdk.services.dynamodb.DynamoDbClient;
import software.amazon.awssdk.services.dynamodb.model.*;

@Repository
public class DynamoDbTicketReadModelRepository implements TicketReadModelRepository {
  private final DynamoDbClient dynamoDb;
  private final String tableName;

  public DynamoDbTicketReadModelRepository(
      @Value("${nyxos.aws.region:us-east-1}") String region,
      @Value("${nyxos.dynamodb.tickets-table:nyxos-qa-tickets-read}") String tableName) {
    this.dynamoDb = DynamoDbClient.builder().region(Region.of(region)).build();
    this.tableName = tableName;
  }

  @Override
  public void upsert(TicketReadView view) {
    Map<String, AttributeValue> item = Map.of(
        "ticketId", AttributeValue.fromS(view.ticketId()),
        "orderId", AttributeValue.fromS(view.orderId()),
        "eventId", AttributeValue.fromS(view.eventId()),
        "userId", AttributeValue.fromS(view.userId()),
        "ticketType", AttributeValue.fromS(view.ticketType()),
        "status", AttributeValue.fromS(view.status()),
        "issuedAt", AttributeValue.fromS(view.issuedAt())
    );
    dynamoDb.putItem(PutItemRequest.builder().tableName(tableName).item(item).build());
  }

  @Override
  public void updateStatus(String ticketId, String status) {
    dynamoDb.updateItem(UpdateItemRequest.builder()
        .tableName(tableName)
        .key(Map.of("ticketId", AttributeValue.fromS(ticketId)))
        .updateExpression("SET #st = :s")
        .expressionAttributeNames(Map.of("#st", "status"))
        .expressionAttributeValues(Map.of(":s", AttributeValue.fromS(status)))
        .build());
  }

  @Override
  public List<TicketReadView> findByUserId(UUID userId) {
    QueryResponse response = dynamoDb.query(QueryRequest.builder()
        .tableName(tableName)
        .indexName("gsi-user-tickets")
        .keyConditionExpression("userId = :uid")
        .expressionAttributeValues(Map.of(":uid", AttributeValue.fromS(userId.toString())))
        .build());

    return response.items().stream().map(item -> new TicketReadView(
        item.get("ticketId").s(),
        item.get("orderId").s(),
        item.get("eventId").s(),
        item.get("userId").s(),
        item.get("ticketType").s(),
        item.get("status").s(),
        item.get("issuedAt").s()
    )).toList();
  }
}