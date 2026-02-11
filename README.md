# NACHA Processor - Spring Boot Edition

A complete Spring Boot application for processing NACHA (ACH) files with REST API, database persistence, and automated report generation.

## 🚀 What's New in Spring Boot Version

This is the **full-featured** conversion of our NACHA processor to Spring Boot, adding:

✅ **REST API** - Upload files and get reports via HTTP endpoints  
✅ **Database Persistence** - All data stored in H2 (dev) or PostgreSQL (prod)  
✅ **Dependency Injection** - Clean architecture with Spring Services  
✅ **Auto Report Generation** - Reports generated on upload or on-demand  
✅ **File Storage Management** - Organized storage for uploads and reports  
✅ **API Documentation** - Interactive Swagger UI  
✅ **Transaction Management** - ACID compliance for data integrity  
✅ **Exception Handling** - Centralized error handling  
✅ **Easy Deployment** - Single JAR with embedded Tomcat  

## 📦 Project Structure

```
nacha-spring-boot/
├── src/main/java/com/payments/nacha/
│   ├── controller/          # REST API endpoints
│   │   ├── NachaFileController.java
│   │   └── ReportController.java
│   │
│   ├── service/             # Business logic layer
│   │   ├── NachaProcessingService.java
│   │   ├── NachaParserService.java
│   │   ├── FileStorageService.java
│   │   └── ReportGenerationService.java
│   │
│   ├── repository/          # Data access layer (Spring Data JPA)
│   │   ├── NachaFileRepository.java
│   │   ├── BatchRepository.java
│   │   ├── TransactionRepository.java
│   │   └── ReportRepository.java
│   │
│   ├── entity/              # JPA entities (database models)
│   │   ├── NachaFileEntity.java
│   │   ├── BatchEntity.java
│   │   ├── TransactionEntity.java
│   │   ├── AddendaEntity.java
│   │   └── ReportEntity.java
│   │
│   ├── dto/                 # Data Transfer Objects (API models)
│   │   ├── FileUploadRequest.java
│   │   ├── FileUploadResponse.java
│   │   ├── FileDetailsResponse.java
│   │   └── TransactionSummaryDTO.java
│   │
│   ├── exception/           # Custom exceptions & handlers
│   │   ├── GlobalExceptionHandler.java
│   │   ├── FileProcessingException.java
│   │   └── ResourceNotFoundException.java
│   │
│   └── NachaProcessorApplication.java  # Main Spring Boot app
│
├── src/main/resources/
│   └── application.properties  # Configuration
│
└── pom.xml                     # Maven dependencies
```

## 🏗️ Architecture

### Layered Architecture

```
┌─────────────────────────────────────────┐
│         REST Controllers                │  ← HTTP endpoints
│  (NachaFileController, ReportController)│
└─────────────────────────────────────────┘
                    ↓
┌─────────────────────────────────────────┐
│         Service Layer                   │  ← Business logic
│  (Processing, Parsing, Storage, Reports)│
└─────────────────────────────────────────┘
                    ↓
┌─────────────────────────────────────────┐
│    Repository Layer (Spring Data JPA)   │  ← Data access
│  (File, Batch, Transaction, Report)     │
└─────────────────────────────────────────┘
                    ↓
┌─────────────────────────────────────────┐
│           Database (H2/PostgreSQL)      │  ← Persistence
└─────────────────────────────────────────┘
```

### Request Flow Example

```
1. Client uploads NACHA file → POST /api/files/upload
                                      ↓
2. NachaFileController receives request
                                      ↓
3. NachaProcessingService.processFile()
   ├── FileStorageService stores file
   ├── NachaParserService parses file
   ├── Entities created and persisted
   └── ReportGenerationService generates reports
                                      ↓
4. Response with file ID, stats, report links
                                      ↓
5. Client downloads report → GET /api/reports/{id}/download
```

## 🛠️ Quick Start

### Prerequisites

- Java 17 or higher
- Maven 3.6+
- (Optional) PostgreSQL for production

### Build & Run

```bash
# Clone/download the project
cd nacha-spring-boot

# Build
mvn clean package

# Run
java -jar target/nacha-spring-boot-1.0.0.jar

# Or use Spring Boot Maven plugin
mvn spring-boot:run
```

The application will start on **http://localhost:8080**

### Access Points

- **API Base**: http://localhost:8080/api
- **Swagger UI**: http://localhost:8080/swagger-ui.html
- **H2 Console**: http://localhost:8080/h2-console (dev only)
  - JDBC URL: `jdbc:h2:mem:nachadb`
  - Username: `sa`
  - Password: (leave blank)

## 📡 API Endpoints

### File Processing

#### Upload & Process File
```bash
POST /api/files/upload
Content-Type: multipart/form-data

Parameters:
- file: NACHA file (required)
- reportFormat: EXCEL|CSV|PDF (optional, default: EXCEL)
- grouping: ODFI|RDFI|BOTH|NONE (optional, default: BOTH)
- reportType: TRANSACTION_SUMMARY|SETTLEMENT_REPORT|RETURN_REPORT|DETAILED_TRANSACTION
- generateReports: boolean (optional, default: true)

Response: FileUploadResponse with file ID, stats, and report links
```

Example using curl:
```bash
curl -X POST "http://localhost:8080/api/files/upload?generateReports=true" \
  -F "file=@sample_nacha.txt" \
  -F "reportFormat=EXCEL" \
  -F "grouping=BOTH"
```

#### Get All Files
```bash
GET /api/files

Response: List of all processed files with summaries
```

#### Get File Details
```bash
GET /api/files/{fileId}

Response: Detailed file information including batches and statistics
```

#### Get Transaction Summaries
```bash
GET /api/files/{fileId}/summary?groupBy=ODFI

Parameters:
- groupBy: ODFI or RDFI (default: ODFI)

Response: List of transaction summaries grouped by bank
```

#### Delete File
```bash
DELETE /api/files/{fileId}

Response: 204 No Content
```

### Report Management

#### Generate Reports
```bash
POST /api/reports/generate/{fileId}

Parameters:
- reportType: TRANSACTION_SUMMARY|SETTLEMENT_REPORT|RETURN_REPORT|DETAILED_TRANSACTION
- format: EXCEL|CSV|PDF
- grouping: ODFI|RDFI|BOTH|NONE

Response: List of generated reports
```

#### Download Report
```bash
GET /api/reports/{reportId}/download

Response: Report file (Excel, CSV, or PDF)
```

#### Get Reports for File
```bash
GET /api/reports/file/{fileId}

Response: List of all reports for a specific file
```

#### Delete Report
```bash
DELETE /api/reports/{reportId}

Response: 204 No Content
```

## 💾 Database Schema

### Main Tables

**nacha_files**
- Stores file metadata and processing status
- Statistics: batch count, entry count, amounts
- Relationships: One-to-Many with batches and reports

**batches**
- Batch header information
- Company name, SEC code, ODFI routing
- Relationships: Many-to-One with files, One-to-Many with transactions

**transactions**
- Individual transaction details
- Amount, account, individual name
- Return status and reason codes
- Relationships: Many-to-One with batches, One-to-Many with addenda

**addenda_records**
- Additional transaction data
- Return/NOC information
- Relationships: Many-to-One with transactions

**reports**
- Generated report metadata
- Storage path, format, type
- Relationships: Many-to-One with files

## 🔧 Configuration

### Development (H2 Database)

Default configuration uses H2 in-memory database. Perfect for development and testing.

```properties
spring.datasource.url=jdbc:h2:mem:nachadb
spring.jpa.hibernate.ddl-auto=create-drop
```

### Production (PostgreSQL)

For production, create a `application-prod.properties` file:

```properties
spring.config.activate.on-profile=prod

# PostgreSQL
spring.datasource.url=jdbc:postgresql://localhost:5432/nachadb
spring.datasource.username=nacha_user
spring.datasource.password=your_secure_password

spring.jpa.database-platform=org.hibernate.dialect.PostgreSQLDialect
spring.jpa.hibernate.ddl-auto=validate

# Disable H2 console
spring.h2.console.enabled=false
```

Run with profile:
```bash
java -jar nacha-spring-boot-1.0.0.jar --spring.profiles.active=prod
```

### File Storage Configuration

```properties
app.storage.uploads-dir=uploads    # Where uploaded files are stored
app.storage.reports-dir=reports    # Where generated reports are stored
```

For production, use absolute paths:
```properties
app.storage.uploads-dir=/var/nacha/uploads
app.storage.reports-dir=/var/nacha/reports
```

## 📊 Example Workflow

### 1. Upload a NACHA File

```bash
curl -X POST "http://localhost:8080/api/files/upload" \
  -F "file=@transactions.txt" \
  -F "reportFormat=EXCEL" \
  -F "grouping=BOTH"
```

Response:
```json
{
  "fileId": 1,
  "fileName": "transactions.txt",
  "status": "COMPLETED",
  "batchCount": 3,
  "totalEntryCount": 150,
  "totalCreditAmount": 25000.00,
  "totalDebitAmount": 18000.00,
  "netAmount": 7000.00,
  "reports": [
    {
      "reportId": 1,
      "reportName": "transactions_transaction_summary_20260207_143022.xlsx",
      "reportType": "TRANSACTION_SUMMARY",
      "format": "EXCEL",
      "downloadUrl": "/api/reports/1/download"
    }
  ]
}
```

### 2. View File Details

```bash
curl http://localhost:8080/api/files/1
```

### 3. Download Report

```bash
curl -O -J http://localhost:8080/api/reports/1/download
```

### 4. Get Transaction Summaries

```bash
curl "http://localhost:8080/api/files/1/summary?groupBy=RDFI"
```

## 🧪 Testing with Swagger UI

1. Start the application
2. Open http://localhost:8080/swagger-ui.html
3. Try the `/api/files/upload` endpoint
4. Upload a test NACHA file
5. Use the returned `fileId` to explore other endpoints

## 🔍 Monitoring & Debugging

### H2 Console (Development)

Access the database directly:
1. Go to http://localhost:8080/h2-console
2. JDBC URL: `jdbc:h2:mem:nachadb`
3. Username: `sa`, Password: (blank)
4. Click "Connect"

You can now run SQL queries to inspect data:
```sql
SELECT * FROM nacha_files;
SELECT * FROM batches WHERE nacha_file_id = 1;
SELECT * FROM transactions WHERE is_return = true;
```

### Logs

Application logs show processing details:
```
2026-02-07 14:30:22 - Processing NACHA file: transactions.txt
2026-02-07 14:30:23 - Parsed 3 batches with 150 total entries
2026-02-07 14:30:23 - Successfully processed file ID: 1
2026-02-07 14:30:24 - Generated 1 reports for file ID: 1
```

## 🚀 Deployment

### As a JAR

```bash
# Build
mvn clean package -DskipTests

# Run
java -jar target/nacha-spring-boot-1.0.0.jar --spring.profiles.active=prod
```

### As a Docker Container

Create `Dockerfile`:
```dockerfile
FROM openjdk:17-jdk-slim
COPY target/nacha-spring-boot-1.0.0.jar app.jar
EXPOSE 8080
ENTRYPOINT ["java","-jar","/app.jar"]
```

Build and run:
```bash
docker build -t nacha-processor .
docker run -p 8080:8080 nacha-processor
```

### Environment Variables

Override properties using environment variables:
```bash
export SPRING_DATASOURCE_URL=jdbc:postgresql://db-server:5432/nachadb
export SPRING_DATASOURCE_USERNAME=nacha_user
export SPRING_DATASOURCE_PASSWORD=secure_password
export APP_STORAGE_UPLOADS_DIR=/data/uploads
export APP_STORAGE_REPORTS_DIR=/data/reports

java -jar nacha-spring-boot-1.0.0.jar
```

## 🆚 Comparison: Standalone vs Spring Boot

| Feature | Standalone | Spring Boot |
|---------|-----------|-------------|
| **Architecture** | CLI application | REST API + Web Service |
| **Data Persistence** | None | Database (H2/PostgreSQL) |
| **File Processing** | One-time | Upload & process via API |
| **Report Access** | Local filesystem | Download via HTTP |
| **Integration** | Manual execution | API calls from any client |
| **Scalability** | Single process | Horizontal scaling possible |
| **State Management** | Stateless | Database tracks everything |
| **User Interface** | Command line | Swagger UI + API clients |

## 🎯 Use Cases

### Use Case 1: Daily Processing Service
Set up a cron job or scheduled task to POST files:
```bash
#!/bin/bash
for file in /incoming/*.txt; do
  curl -X POST "http://nacha-server:8080/api/files/upload" \
    -F "file=@$file" \
    -F "generateReports=true"
  mv "$file" /processed/
done
```

### Use Case 2: Web Application Integration
Your web app can integrate via REST API:
```javascript
async function uploadNachaFile(file) {
  const formData = new FormData();
  formData.append('file', file);
  formData.append('reportFormat', 'EXCEL');
  
  const response = await fetch('http://localhost:8080/api/files/upload', {
    method: 'POST',
    body: formData
  });
  
  const result = await response.json();
  return result;
}
```

### Use Case 3: Microservices Architecture
Deploy as a microservice in your payment processing pipeline:
```
Payment Gateway → NACHA Processor API → Reporting Dashboard
                       ↓
                  PostgreSQL
```

## 🔐 Security Considerations

For production deployment:

1. **Add Authentication**: Implement Spring Security
2. **Enable HTTPS**: Use SSL/TLS certificates
3. **Validate Inputs**: Additional file validation
4. **Rate Limiting**: Prevent abuse
5. **Secure Database**: Strong passwords, network isolation
6. **File Encryption**: Encrypt stored files at rest
7. **Audit Logging**: Track who uploads/downloads what

## 📈 Performance Tips

1. **Database Tuning**: Add indexes for common queries
2. **Async Processing**: Process large files asynchronously
3. **Batch Operations**: Use JPA batch inserts
4. **Connection Pooling**: Configure HikariCP properly
5. **File Streaming**: Don't load entire files in memory
6. **Report Caching**: Cache frequently accessed reports

## 🛠️ Extending the Application

### Add New Report Type

1. Add enum to `ReportEntity.ReportType`
2. Implement generation logic in `ReportGenerationService`
3. Update API documentation

### Add New Validation

Update `NachaParserService` to add custom validations:
```java
private void validateTransaction(TransactionEntity txn) {
    if (txn.getAmount().compareTo(new BigDecimal("1000000")) > 0) {
        throw new ValidationException("Transaction exceeds limit");
    }
}
```

### Add Async Processing

```java
@Async
@Transactional
public CompletableFuture<FileUploadResponse> processFileAsync(MultipartFile file) {
    // Long-running processing
    return CompletableFuture.completedFuture(response);
}
```

## 📚 What You Learned

By building this Spring Boot application, you now understand:

✅ **Spring Boot Architecture** - Controllers, Services, Repositories  
✅ **REST API Design** - HTTP methods, status codes, request/response  
✅ **JPA/Hibernate** - Entity mapping, relationships, queries  
✅ **Dependency Injection** - Spring's IoC container  
✅ **Transaction Management** - ACID properties  
✅ **File Handling** - Upload, storage, download  
✅ **Exception Handling** - Centralized error handling  
✅ **API Documentation** - Swagger/OpenAPI  
✅ **Database Integration** - H2 and PostgreSQL  
✅ **Configuration Management** - Properties and profiles  

## 🎉 You Did It!

You now have a **production-ready Spring Boot application** that:
- Processes NACHA files via REST API
- Persists all data to a database
- Generates downloadable reports
- Provides comprehensive API documentation
- Can scale horizontally
- Is ready for deployment

**Next Steps:**
1. Deploy to a cloud platform (AWS, Azure, GCP)
2. Add authentication and authorization
3. Create a frontend UI
4. Implement async processing for large files
5. Add monitoring and alerting
6. Set up CI/CD pipeline

Great job on completing the conversion! 🚀
