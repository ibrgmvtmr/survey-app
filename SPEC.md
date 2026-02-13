# Survey App — Full Design Specification

---

## 1. High-Level Architecture

```
┌─────────────────────────────────────────────────────────┐
│                    Vue 3 + Vite SPA                     │
│  ┌──────────┐ ┌──────────┐ ┌────────────┐ ┌──────────┐ │
│  │  Auth    │ │  User    │ │   Admin    │ │  Shared  │ │
│  │  Pages   │ │  Pages   │ │   Pages    │ │Components│ │
│  └────┬─────┘ └────┬─────┘ └─────┬──────┘ └──────────┘ │
│       └─────────────┴─────────────┘                     │
│                     │ Axios (JWT Bearer)                 │
└─────────────────────┼───────────────────────────────────┘
                      │ HTTP/REST (JSON)
┌─────────────────────┼───────────────────────────────────┐
│  Spring Boot 3.x    │                                   │
│  ┌──────────────────▼──────────────────┐                │
│  │         Controllers (REST)          │  ← thin: validate + delegate
│  │  Auth │ AdminSurvey │ Survey │ ...  │                │
│  └──────────────────┬──────────────────┘                │
│  ┌──────────────────▼──────────────────┐                │
│  │           Services (Business)       │  ← transactions, logic
│  │  Auth │ Survey │ Submission │ Result│                │
│  └──────────────────┬──────────────────┘                │
│  ┌──────────────────▼──────────────────┐                │
│  │        Repositories (JPA)           │  ← Spring Data JPA
│  └──────────────────┬──────────────────┘                │
│                     │                                   │
│  ┌──────────────────▼──────────────────┐                │
│  │        H2 Database (file-based)     │                │
│  └─────────────────────────────────────┘                │
│                                                         │
│  Cross-cutting: Spring Security (JWT), @Async,          │
│                 GlobalExceptionHandler, MapStruct        │
└─────────────────────────────────────────────────────────┘
```

**Why file-based H2 (not in-memory)?**
File-based H2 (`jdbc:h2:file:./data/surveydb`) persists data across server restarts, which is essential during development and for a realistic demo. In-memory mode loses all data on restart — frustrating when building and testing admin workflows. File-based H2 is still zero-config (no external DB process), still fast, and JPA/Hibernate DDL-auto handles schema creation.

**Why JWT (not sessions)?**
JWT keeps the backend stateless — no server-side session store needed. This simplifies horizontal scaling (irrelevant here, but it's the idiomatic Spring Security approach for SPAs). The Vue app stores the token in memory (with optional localStorage fallback) and attaches it via Axios interceptor. Token expiry + refresh is straightforward.

**Why PrimeVue?**
PrimeVue offers the richest set of pre-built form components (radio groups, checkboxes, text areas, data tables, charts, toasts, dialogs) out-of-the-box with a clean default theme. For a survey app that needs varied form inputs, data tables for admin, and charts for results, PrimeVue minimizes custom component work compared to Tailwind (too low-level) or Element Plus (less maintained for Vue 3). Vuetify 3 is a close second but PrimeVue's Chart component (Chart.js wrapper) is convenient for results visualization.

---

## 2. Domain Model & Database Schema

### 2.1 Entity-Relationship Diagram (Text)

```
User ──────────< Submission >────────── Survey
 │                   │                    │
 │                   │                    │
 └── Role (enum)     │               Question
                     │                │      │
                  Answer ─────────────┘   Option
                     │                       │
                     └───────────────────────┘
                       (selected options)

Cardinalities:
  User          1 ──< * Submission
  Survey        1 ──< * Submission
  Survey        1 ──< * Question       (ordered)
  Question      1 ──< * Option         (ordered, for choice types)
  Submission    1 ──< * Answer
  Answer        * >──  1 Question
  Answer        * >──< * Option        (many-to-many for selected options)

Unique constraint: (user_id, survey_id) on Submission table
```

### 2.2 Schema Definition

```sql
-- USERS
CREATE TABLE users (
    id          BIGINT AUTO_INCREMENT PRIMARY KEY,
    username    VARCHAR(50)  NOT NULL UNIQUE,
    email       VARCHAR(255) NOT NULL UNIQUE,
    password    VARCHAR(255) NOT NULL,          -- BCrypt hash
    role        VARCHAR(20)  NOT NULL DEFAULT 'USER',  -- USER | ADMIN
    created_at  TIMESTAMP    NOT NULL DEFAULT CURRENT_TIMESTAMP
);

-- SURVEYS
CREATE TABLE surveys (
    id          BIGINT AUTO_INCREMENT PRIMARY KEY,
    title       VARCHAR(255) NOT NULL,
    description TEXT,
    status      VARCHAR(20)  NOT NULL DEFAULT 'DRAFT',  -- DRAFT | PUBLISHED | ARCHIVED
    created_by  BIGINT       NOT NULL REFERENCES users(id),
    created_at  TIMESTAMP    NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at  TIMESTAMP    NOT NULL DEFAULT CURRENT_TIMESTAMP
);

-- QUESTIONS
CREATE TABLE questions (
    id          BIGINT AUTO_INCREMENT PRIMARY KEY,
    survey_id   BIGINT       NOT NULL REFERENCES surveys(id) ON DELETE CASCADE,
    text        VARCHAR(1000) NOT NULL,
    type        VARCHAR(20)  NOT NULL,  -- SINGLE_CHOICE | MULTIPLE_CHOICE | FREE_TEXT
    required    BOOLEAN      NOT NULL DEFAULT TRUE,
    sort_order  INT          NOT NULL DEFAULT 0,
    CONSTRAINT uq_question_order UNIQUE (survey_id, sort_order)
);

-- OPTIONS (for choice questions)
CREATE TABLE options (
    id          BIGINT AUTO_INCREMENT PRIMARY KEY,
    question_id BIGINT       NOT NULL REFERENCES questions(id) ON DELETE CASCADE,
    text        VARCHAR(500) NOT NULL,
    sort_order  INT          NOT NULL DEFAULT 0
);

-- SUBMISSIONS (one per user per survey)
CREATE TABLE submissions (
    id          BIGINT AUTO_INCREMENT PRIMARY KEY,
    survey_id   BIGINT    NOT NULL REFERENCES surveys(id),
    user_id     BIGINT    NOT NULL REFERENCES users(id),
    submitted_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT uq_user_survey UNIQUE (user_id, survey_id)
);

-- ANSWERS (one per question per submission)
CREATE TABLE answers (
    id            BIGINT AUTO_INCREMENT PRIMARY KEY,
    submission_id BIGINT       NOT NULL REFERENCES submissions(id) ON DELETE CASCADE,
    question_id   BIGINT       NOT NULL REFERENCES questions(id),
    text_value    TEXT,                          -- for FREE_TEXT answers
    CONSTRAINT uq_answer UNIQUE (submission_id, question_id)
);

-- ANSWER_OPTIONS (selected options for choice answers — join table)
CREATE TABLE answer_options (
    answer_id   BIGINT NOT NULL REFERENCES answers(id) ON DELETE CASCADE,
    option_id   BIGINT NOT NULL REFERENCES options(id),
    PRIMARY KEY (answer_id, option_id)
);

-- RESULT_SNAPSHOTS (precomputed aggregates — async)
CREATE TABLE result_snapshots (
    id           BIGINT AUTO_INCREMENT PRIMARY KEY,
    survey_id    BIGINT    NOT NULL REFERENCES surveys(id),
    total_submissions INT  NOT NULL DEFAULT 0,
    snapshot_data TEXT     NOT NULL,  -- JSON blob of aggregated results
    computed_at  TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT uq_snapshot_survey UNIQUE (survey_id)
);
```

### 2.3 "One Submission Per User Per Survey" Enforcement

Three layers of enforcement:

1. **Database**: `UNIQUE (user_id, survey_id)` on `submissions` table — the ultimate guarantee. Any duplicate insert throws a constraint violation.
2. **Service layer**: Before creating a submission, the service calls `submissionRepository.existsByUserIdAndSurveyId(userId, surveyId)`. If true, throws `DuplicateSubmissionException`.
3. **Frontend**: After loading a survey, the UI checks a `/api/surveys/{id}/my-submission` endpoint. If a submission exists, the "Take Survey" button is replaced with "Already Submitted."

The DB constraint handles race conditions where two requests slip past the service check simultaneously — one will succeed, one will get a `DataIntegrityViolationException`, caught and translated to a 409 Conflict.

---

## 3. Full REST API Specification

### 3.1 Auth

| Method | Path | Request DTO | Response DTO | Role | Codes |
|--------|------|-------------|-------------|------|-------|
| POST | `/api/auth/register` | `RegisterRequest` | `AuthResponse` | PUBLIC | 201, 400, 409 |
| POST | `/api/auth/login` | `LoginRequest` | `AuthResponse` | PUBLIC | 200, 401 |
| GET | `/api/auth/me` | — | `UserView` | ANY | 200, 401 |

```
RegisterRequest { username: String, email: String, password: String }
LoginRequest    { username: String, password: String }
AuthResponse    { token: String, username: String, role: String, expiresIn: Long }
UserView        { id: Long, username: String, email: String, role: String }
```

### 3.2 Admin — Survey Management

| Method | Path | Request DTO | Response DTO | Role | Codes |
|--------|------|-------------|-------------|------|-------|
| GET | `/api/admin/surveys` | `?page=0&size=10&status=` | `Page<SurveyListView>` | ADMIN | 200 |
| POST | `/api/admin/surveys` | `SurveyCreate` | `SurveyDetailView` | ADMIN | 201, 400 |
| GET | `/api/admin/surveys/{id}` | — | `SurveyDetailView` | ADMIN | 200, 404 |
| PUT | `/api/admin/surveys/{id}` | `SurveyUpdate` | `SurveyDetailView` | ADMIN | 200, 400, 404 |
| DELETE | `/api/admin/surveys/{id}` | — | — | ADMIN | 204, 404 |
| PATCH | `/api/admin/surveys/{id}/status` | `StatusChange` | `SurveyListView` | ADMIN | 200, 400, 404 |
| POST | `/api/admin/surveys/{id}/questions` | `QuestionCreate` | `QuestionView` | ADMIN | 201, 400, 404 |
| PUT | `/api/admin/surveys/{id}/questions/{qId}` | `QuestionUpdate` | `QuestionView` | ADMIN | 200, 400, 404 |
| DELETE | `/api/admin/surveys/{id}/questions/{qId}` | — | — | ADMIN | 204, 404 |
| PUT | `/api/admin/surveys/{id}/questions/reorder` | `ReorderRequest` | `List<QuestionView>` | ADMIN | 200, 400 |

```
SurveyCreate   { title: String, description: String? }
SurveyUpdate   { title: String, description: String? }
StatusChange   { status: "PUBLISHED" | "ARCHIVED" | "DRAFT" }
SurveyListView { id, title, status, questionCount, submissionCount, createdAt, updatedAt }
SurveyDetailView { id, title, description, status, questions: List<QuestionView>, createdAt, updatedAt }

QuestionCreate { text: String, type: QuestionType, required: Boolean, sortOrder: Int,
                 options: List<OptionCreate>? }
QuestionUpdate { text: String, type: QuestionType, required: Boolean, sortOrder: Int,
                 options: List<OptionUpdate>? }
QuestionView   { id, text, type, required, sortOrder, options: List<OptionView> }

OptionCreate   { text: String, sortOrder: Int }
OptionUpdate   { id: Long?, text: String, sortOrder: Int }  // null id = new option
OptionView     { id, text, sortOrder }

ReorderRequest { questionIds: List<Long> }  // ordered list
```

### 3.3 User — Survey Taking

| Method | Path | Request DTO | Response DTO | Role | Codes |
|--------|------|-------------|-------------|------|-------|
| GET | `/api/surveys` | `?page=0&size=10&search=` | `Page<SurveyListView>` | USER | 200 |
| GET | `/api/surveys/{id}` | — | `SurveyTakeView` | USER | 200, 404 |
| GET | `/api/surveys/{id}/my-submission` | — | `SubmissionView?` | USER | 200, 404 |
| POST | `/api/surveys/{id}/submissions` | `SubmissionCreate` | `SubmissionView` | USER | 201, 400, 404, 409 |
| GET | `/api/my-submissions` | `?page=0&size=10` | `Page<SubmissionSummary>` | USER | 200 |

```
SurveyTakeView     { id, title, description, questions: List<QuestionView>, alreadySubmitted: Boolean }
SubmissionCreate   { answers: List<AnswerCreate> }
AnswerCreate       { questionId: Long, textValue: String?, selectedOptionIds: List<Long>? }
SubmissionView     { id, surveyId, surveyTitle, submittedAt, answers: List<AnswerView> }
AnswerView         { questionId, questionText, textValue, selectedOptions: List<OptionView> }
SubmissionSummary  { id, surveyId, surveyTitle, submittedAt }
```

### 3.4 Admin — Results

| Method | Path | Request DTO | Response DTO | Role | Codes |
|--------|------|-------------|-------------|------|-------|
| GET | `/api/admin/surveys/{id}/results` | — | `SurveyResultView` | ADMIN | 200, 404 |
| GET | `/api/admin/surveys/{id}/results/submissions` | `?page=0&size=20` | `Page<SubmissionView>` | ADMIN | 200 |
| GET | `/api/admin/surveys/{id}/results/export` | — | CSV file | ADMIN | 200, 404 |

```
SurveyResultView {
    surveyId, surveyTitle, totalSubmissions,
    questions: List<QuestionResultView>
}
QuestionResultView {
    questionId, questionText, questionType,
    optionResults: List<OptionResult>?,   // for choice questions
    textResponses: List<String>?          // for free text (first N, with total count)
}
OptionResult { optionId, optionText, count: Int, percentage: Double }
```

---

## 4. Security Approach & Configuration

### 4.1 JWT Flow

```
1. User POSTs /api/auth/login with credentials
2. Server validates, generates JWT (HS256, 24h expiry), returns it
3. Vue stores token in Pinia (memory) + localStorage (persistence across refreshes)
4. Every Axios request includes: Authorization: Bearer <token>
5. JwtAuthenticationFilter extracts token, validates, sets SecurityContext
6. On 401 response, Axios interceptor redirects to /login
```

### 4.2 Spring Security Config Outline

```java
@Configuration
@EnableWebSecurity
@EnableMethodSecurity
public class SecurityConfig {

    private final JwtAuthenticationFilter jwtFilter;
    private final UserDetailsService userDetailsService;

    @Bean
    public SecurityFilterChain filterChain(HttpSecurity http) throws Exception {
        return http
            .csrf(csrf -> csrf.disable())                    // stateless, no CSRF needed
            .cors(cors -> cors.configurationSource(corsConfig()))
            .sessionManagement(sm -> sm.sessionCreationPolicy(STATELESS))
            .authorizeHttpRequests(auth -> auth
                .requestMatchers("/api/auth/**").permitAll()
                .requestMatchers("/api/admin/**").hasRole("ADMIN")
                .requestMatchers("/api/surveys/**").hasAnyRole("USER", "ADMIN")
                .requestMatchers("/api/my-submissions/**").hasAnyRole("USER", "ADMIN")
                .requestMatchers(
                    "/swagger-ui/**", "/v3/api-docs/**"
                ).permitAll()
                .anyRequest().authenticated()
            )
            .addFilterBefore(jwtFilter, UsernamePasswordAuthenticationFilter.class)
            .build();
    }

    @Bean
    public PasswordEncoder passwordEncoder() {
        return new BCryptPasswordEncoder();
    }

    @Bean
    public AuthenticationManager authManager(AuthenticationConfiguration config)
            throws Exception {
        return config.getAuthenticationManager();
    }

    private CorsConfigurationSource corsConfig() {
        CorsConfiguration config = new CorsConfiguration();
        config.setAllowedOrigins(List.of("http://localhost:5173"));  // Vite dev
        config.setAllowedMethods(List.of("GET", "POST", "PUT", "PATCH", "DELETE", "OPTIONS"));
        config.setAllowedHeaders(List.of("*"));
        config.setAllowCredentials(true);
        UrlBasedCorsConfigurationSource source = new UrlBasedCorsConfigurationSource();
        source.registerCorsConfiguration("/api/**", config);
        return source;
    }
}
```

### 4.3 JWT Filter

```java
@Component
public class JwtAuthenticationFilter extends OncePerRequestFilter {

    private final JwtTokenProvider tokenProvider;
    private final UserDetailsService userDetailsService;

    @Override
    protected void doFilterInternal(HttpServletRequest request,
                                     HttpServletResponse response,
                                     FilterChain chain) throws ServletException, IOException {
        String header = request.getHeader("Authorization");
        if (header != null && header.startsWith("Bearer ")) {
            String token = header.substring(7);
            if (tokenProvider.validateToken(token)) {
                String username = tokenProvider.getUsername(token);
                UserDetails details = userDetailsService.loadUserByUsername(username);
                var auth = new UsernamePasswordAuthenticationToken(
                    details, null, details.getAuthorities());
                SecurityContextHolder.getContext().setAuthentication(auth);
            }
        }
        chain.doFilter(request, response);
    }
}
```

### 4.4 Security Hardening Notes

- **Input validation**: All DTOs annotated with `@NotBlank`, `@Size`, `@Valid` — Jakarta Bean Validation. Controllers use `@Valid @RequestBody`.
- **Password policy**: Minimum 8 characters enforced via `@Size(min = 8)` on registration DTO.
- **Error masking**: Global exception handler never leaks stack traces. Auth failures return generic "Invalid credentials."
- **SQL injection**: Not applicable — JPA parameterized queries.
- **XSS**: Backend returns JSON only. Frontend uses Vue's built-in escaping (no `v-html` with user content).
- **Rate limiting**: Out of scope for MVP, but could add `bucket4j` later.

---

## 5. Async Tasks Design

### 5.1 Task 1: Result Snapshot Computation

**Trigger**: After every submission is saved.
**Why async**: Aggregating counts across all submissions for a survey with many responses could take 50–200ms. The user doesn't need to wait for this — they just need confirmation that their submission was saved.

```java
@Service
public class SubmissionService {

    private final ResultSnapshotService snapshotService;

    @Transactional
    public SubmissionView submitSurvey(Long surveyId, Long userId, SubmissionCreate dto) {
        // ... validate and save submission + answers ...
        Submission saved = submissionRepository.save(submission);

        // Fire-and-forget: recompute the results snapshot
        snapshotService.recomputeAsync(surveyId);

        return submissionMapper.toView(saved);
    }
}

@Service
public class ResultSnapshotService {

    @Async
    public void recomputeAsync(Long surveyId) {
        // Aggregate counts from answers + answer_options
        // Serialize to JSON
        // Upsert into result_snapshots table
        ResultSnapshot snapshot = resultSnapshotRepository
            .findBySurveyId(surveyId)
            .orElse(new ResultSnapshot(surveyId));
        snapshot.setTotalSubmissions(submissionRepository.countBySurveyId(surveyId));
        snapshot.setSnapshotData(computeAggregateJson(surveyId));
        snapshot.setComputedAt(Instant.now());
        resultSnapshotRepository.save(snapshot);
    }
}
```

**Consistency**: The snapshot is eventually consistent (within milliseconds). The admin results endpoint first checks if a snapshot exists and is recent; if not, it falls back to a live query. This is safe because stale counts by a second or two are perfectly acceptable for survey results.

### 5.2 Task 2: Scheduled Token Cleanup (Lightweight)

Not strictly needed with stateless JWT (tokens are self-expiring), but useful if we later add a token blocklist (for logout/revocation):

```java
@Component
public class ScheduledTasks {

    @Scheduled(fixedRate = 3600000)  // every hour
    public void cleanupExpiredBlocklistedTokens() {
        tokenBlocklistRepository.deleteByExpiryBefore(Instant.now());
        log.info("Cleaned up expired blocklisted tokens");
    }
}
```

### 5.3 Async Configuration

```java
@Configuration
@EnableAsync
@EnableScheduling
public class AsyncConfig {

    @Bean(name = "taskExecutor")
    public Executor taskExecutor() {
        ThreadPoolTaskExecutor executor = new ThreadPoolTaskExecutor();
        executor.setCorePoolSize(2);
        executor.setMaxPoolSize(4);
        executor.setQueueCapacity(50);
        executor.setThreadNamePrefix("async-");
        executor.initialize();
        return executor;
    }
}
```

---

## 6. Backend Implementation Details

### 6.1 Entities

```java
// ---------- User ----------
@Entity
@Table(name = "users")
public class User {
    @Id @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false, unique = true, length = 50)
    private String username;

    @Column(nullable = false, unique = true)
    private String email;

    @Column(nullable = false)
    private String password;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private Role role = Role.USER;

    @Column(nullable = false, updatable = false)
    private Instant createdAt = Instant.now();
}

public enum Role { USER, ADMIN }

// ---------- Survey ----------
@Entity
@Table(name = "surveys")
public class Survey {
    @Id @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false)
    private String title;

    @Column(columnDefinition = "TEXT")
    private String description;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private SurveyStatus status = SurveyStatus.DRAFT;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "created_by", nullable = false)
    private User createdBy;

    @OneToMany(mappedBy = "survey", cascade = CascadeType.ALL, orphanRemoval = true)
    @OrderBy("sortOrder ASC")
    private List<Question> questions = new ArrayList<>();

    @Column(nullable = false, updatable = false)
    private Instant createdAt = Instant.now();

    @Column(nullable = false)
    private Instant updatedAt = Instant.now();
}

public enum SurveyStatus { DRAFT, PUBLISHED, ARCHIVED }

// ---------- Question ----------
@Entity
@Table(name = "questions")
public class Question {
    @Id @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "survey_id", nullable = false)
    private Survey survey;

    @Column(nullable = false, length = 1000)
    private String text;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private QuestionType type;

    @Column(nullable = false)
    private boolean required = true;

    @Column(nullable = false)
    private int sortOrder;

    @OneToMany(mappedBy = "question", cascade = CascadeType.ALL, orphanRemoval = true)
    @OrderBy("sortOrder ASC")
    private List<Option> options = new ArrayList<>();
}

public enum QuestionType { SINGLE_CHOICE, MULTIPLE_CHOICE, FREE_TEXT }

// ---------- Option ----------
@Entity
@Table(name = "options")
public class Option {
    @Id @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "question_id", nullable = false)
    private Question question;

    @Column(nullable = false, length = 500)
    private String text;

    @Column(nullable = false)
    private int sortOrder;
}

// ---------- Submission ----------
@Entity
@Table(name = "submissions",
       uniqueConstraints = @UniqueConstraint(columnNames = {"user_id", "survey_id"}))
public class Submission {
    @Id @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "survey_id", nullable = false)
    private Survey survey;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "user_id", nullable = false)
    private User user;

    @OneToMany(mappedBy = "submission", cascade = CascadeType.ALL, orphanRemoval = true)
    private List<Answer> answers = new ArrayList<>();

    @Column(nullable = false, updatable = false)
    private Instant submittedAt = Instant.now();
}

// ---------- Answer ----------
@Entity
@Table(name = "answers",
       uniqueConstraints = @UniqueConstraint(columnNames = {"submission_id", "question_id"}))
public class Answer {
    @Id @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "submission_id", nullable = false)
    private Submission submission;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "question_id", nullable = false)
    private Question question;

    @Column(columnDefinition = "TEXT")
    private String textValue;

    @ManyToMany
    @JoinTable(name = "answer_options",
        joinColumns = @JoinColumn(name = "answer_id"),
        inverseJoinColumns = @JoinColumn(name = "option_id"))
    private Set<Option> selectedOptions = new HashSet<>();
}

// ---------- ResultSnapshot ----------
@Entity
@Table(name = "result_snapshots")
public class ResultSnapshot {
    @Id @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "survey_id", nullable = false, unique = true)
    private Long surveyId;

    @Column(nullable = false)
    private int totalSubmissions;

    @Column(nullable = false, columnDefinition = "TEXT")
    private String snapshotData;  // JSON

    @Column(nullable = false)
    private Instant computedAt;
}
```

### 6.2 Repository Examples

```java
public interface SurveyRepository extends JpaRepository<Survey, Long> {

    Page<Survey> findByStatus(SurveyStatus status, Pageable pageable);

    // Fetch survey with questions and options in one query (avoid N+1)
    @EntityGraph(attributePaths = {"questions", "questions.options"})
    Optional<Survey> findWithQuestionsById(Long id);

    @Query("SELECT s FROM Survey s WHERE s.status = :status " +
           "AND LOWER(s.title) LIKE LOWER(CONCAT('%', :search, '%'))")
    Page<Survey> searchPublished(@Param("status") SurveyStatus status,
                                 @Param("search") String search,
                                 Pageable pageable);
}

public interface SubmissionRepository extends JpaRepository<Submission, Long> {

    boolean existsByUserIdAndSurveyId(Long userId, Long surveyId);

    @EntityGraph(attributePaths = {"answers", "answers.question", "answers.selectedOptions"})
    Optional<Submission> findByUserIdAndSurveyId(Long userId, Long surveyId);

    Page<Submission> findByUserId(Long userId, Pageable pageable);

    long countBySurveyId(Long surveyId);

    @EntityGraph(attributePaths = {"answers", "answers.selectedOptions", "user"})
    Page<Submission> findBySurveyId(Long surveyId, Pageable pageable);
}

public interface AnswerRepository extends JpaRepository<Answer, Long> {

    // For result aggregation: count selected options per question
    @Query("SELECT ao.id, ao.text, COUNT(a) FROM Answer a " +
           "JOIN a.selectedOptions ao " +
           "WHERE a.question.id = :questionId " +
           "GROUP BY ao.id, ao.text ORDER BY COUNT(a) DESC")
    List<Object[]> countOptionSelections(@Param("questionId") Long questionId);

    @Query("SELECT a.textValue FROM Answer a " +
           "WHERE a.question.id = :questionId AND a.textValue IS NOT NULL " +
           "ORDER BY a.submission.submittedAt DESC")
    Page<String> findTextResponses(@Param("questionId") Long questionId, Pageable pageable);
}
```

### 6.3 Avoiding N+1 Queries

| Scenario | Strategy |
|----------|----------|
| Load survey with questions + options (survey builder, take survey) | `@EntityGraph(attributePaths = {"questions", "questions.options"})` on repository method |
| Load submission with answers | `@EntityGraph(attributePaths = {"answers", "answers.question", "answers.selectedOptions"})` |
| List surveys (admin/user) | No joins needed — only survey-level fields. Add `@Query` with `COUNT` subqueries for questionCount/submissionCount via DTO projection |
| Result aggregation | Custom JPQL aggregate queries (GROUP BY) instead of loading all entities |

DTO projection example for survey list:

```java
@Query("SELECT new com.survey.dto.SurveyListView(" +
       "s.id, s.title, s.status, SIZE(s.questions), " +
       "(SELECT COUNT(sub) FROM Submission sub WHERE sub.survey = s), " +
       "s.createdAt, s.updatedAt) " +
       "FROM Survey s WHERE s.status = :status")
Page<SurveyListView> findListByStatus(@Param("status") SurveyStatus status, Pageable pageable);
```

### 6.4 MapStruct Mappers

```java
@Mapper(componentModel = "spring",
        unmappedTargetPolicy = ReportingPolicy.IGNORE,
        nullValuePropertyMappingStrategy = NullValuePropertyMappingStrategy.IGNORE)
public interface SurveyMapper {

    SurveyDetailView toDetailView(Survey survey);

    @Mapping(target = "questionCount", expression = "java(survey.getQuestions().size())")
    @Mapping(target = "submissionCount", ignore = true)  // set manually or via projection
    SurveyListView toListView(Survey survey);

    @Mapping(target = "id", ignore = true)
    @Mapping(target = "status", constant = "DRAFT")
    @Mapping(target = "createdBy", ignore = true)
    @Mapping(target = "questions", ignore = true)
    @Mapping(target = "createdAt", ignore = true)
    @Mapping(target = "updatedAt", ignore = true)
    Survey toEntity(SurveyCreate dto);

    void updateEntity(SurveyUpdate dto, @MappingTarget Survey entity);
}

@Mapper(componentModel = "spring")
public interface QuestionMapper {

    QuestionView toView(Question question);

    List<QuestionView> toViewList(List<Question> questions);

    @Mapping(target = "id", ignore = true)
    @Mapping(target = "survey", ignore = true)
    Question toEntity(QuestionCreate dto);

    void updateEntity(QuestionUpdate dto, @MappingTarget Question entity);
}

@Mapper(componentModel = "spring")
public interface SubmissionMapper {

    @Mapping(target = "surveyId", source = "survey.id")
    @Mapping(target = "surveyTitle", source = "survey.title")
    SubmissionView toView(Submission submission);

    @Mapping(target = "questionText", source = "question.text")
    @Mapping(target = "questionId", source = "question.id")
    AnswerView toAnswerView(Answer answer);
}
```

**Mapping strategy notes**:
- `componentModel = "spring"` makes mappers injectable Spring beans.
- `@MappingTarget` enables update-in-place for PUT operations (no unnecessary object creation).
- Collections like `questions` in `SurveyDetailView` are mapped automatically via the nested `QuestionMapper` when MapStruct detects a matching mapper.
- For the `SurveyListView`, `submissionCount` is often set manually from a count query rather than loading all submissions — the `@Mapping(ignore = true)` marks it for manual population.

### 6.5 Controller Examples

```java
@RestController
@RequestMapping("/api/auth")
@Tag(name = "Authentication")
public class AuthController {

    private final AuthService authService;

    @PostMapping("/register")
    @ResponseStatus(HttpStatus.CREATED)
    public AuthResponse register(@Valid @RequestBody RegisterRequest request) {
        return authService.register(request);
    }

    @PostMapping("/login")
    public AuthResponse login(@Valid @RequestBody LoginRequest request) {
        return authService.login(request);
    }

    @GetMapping("/me")
    public UserView me(@AuthenticationPrincipal UserDetails userDetails) {
        return authService.getCurrentUser(userDetails.getUsername());
    }
}

@RestController
@RequestMapping("/api/admin/surveys")
@Tag(name = "Admin Survey Management")
public class AdminSurveyController {

    private final SurveyService surveyService;

    @GetMapping
    public Page<SurveyListView> list(
            @RequestParam(required = false) SurveyStatus status,
            @PageableDefault(size = 10, sort = "createdAt", direction = DESC) Pageable pageable) {
        return surveyService.listForAdmin(status, pageable);
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public SurveyDetailView create(
            @Valid @RequestBody SurveyCreate dto,
            @AuthenticationPrincipal UserDetails user) {
        return surveyService.create(dto, user.getUsername());
    }

    @GetMapping("/{id}")
    public SurveyDetailView get(@PathVariable Long id) {
        return surveyService.getDetailView(id);
    }

    @PutMapping("/{id}")
    public SurveyDetailView update(@PathVariable Long id,
                                    @Valid @RequestBody SurveyUpdate dto) {
        return surveyService.update(id, dto);
    }

    @DeleteMapping("/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void delete(@PathVariable Long id) {
        surveyService.delete(id);
    }

    @PatchMapping("/{id}/status")
    public SurveyListView changeStatus(@PathVariable Long id,
                                        @Valid @RequestBody StatusChange dto) {
        return surveyService.changeStatus(id, dto);
    }

    @PostMapping("/{id}/questions")
    @ResponseStatus(HttpStatus.CREATED)
    public QuestionView addQuestion(@PathVariable Long id,
                                     @Valid @RequestBody QuestionCreate dto) {
        return surveyService.addQuestion(id, dto);
    }

    @PutMapping("/{surveyId}/questions/{questionId}")
    public QuestionView updateQuestion(@PathVariable Long surveyId,
                                        @PathVariable Long questionId,
                                        @Valid @RequestBody QuestionUpdate dto) {
        return surveyService.updateQuestion(surveyId, questionId, dto);
    }

    @DeleteMapping("/{surveyId}/questions/{questionId}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void deleteQuestion(@PathVariable Long surveyId,
                                @PathVariable Long questionId) {
        surveyService.deleteQuestion(surveyId, questionId);
    }
}

@RestController
@RequestMapping("/api/surveys")
@Tag(name = "User Surveys")
public class SurveyController {

    private final SurveyService surveyService;
    private final SubmissionService submissionService;

    @GetMapping
    public Page<SurveyListView> listPublished(
            @RequestParam(defaultValue = "") String search,
            @PageableDefault(size = 10) Pageable pageable) {
        return surveyService.listPublished(search, pageable);
    }

    @GetMapping("/{id}")
    public SurveyTakeView get(@PathVariable Long id,
                               @AuthenticationPrincipal UserDetails user) {
        return surveyService.getTakeView(id, user.getUsername());
    }

    @GetMapping("/{id}/my-submission")
    public ResponseEntity<SubmissionView> mySubmission(
            @PathVariable Long id,
            @AuthenticationPrincipal UserDetails user) {
        return submissionService.findByUserAndSurvey(user.getUsername(), id)
            .map(ResponseEntity::ok)
            .orElse(ResponseEntity.notFound().build());
    }

    @PostMapping("/{id}/submissions")
    @ResponseStatus(HttpStatus.CREATED)
    public SubmissionView submit(@PathVariable Long id,
                                  @Valid @RequestBody SubmissionCreate dto,
                                  @AuthenticationPrincipal UserDetails user) {
        return submissionService.submit(id, user.getUsername(), dto);
    }
}
```

### 6.6 Service Example

```java
@Service
@Transactional(readOnly = true)
public class SurveyService {

    private final SurveyRepository surveyRepository;
    private final SurveyMapper surveyMapper;
    private final QuestionMapper questionMapper;

    public SurveyDetailView getDetailView(Long id) {
        Survey survey = surveyRepository.findWithQuestionsById(id)
            .orElseThrow(() -> new ResourceNotFoundException("Survey", id));
        return surveyMapper.toDetailView(survey);
    }

    @Transactional
    public SurveyDetailView create(SurveyCreate dto, String username) {
        User user = userRepository.findByUsername(username)
            .orElseThrow(() -> new ResourceNotFoundException("User not found"));
        Survey survey = surveyMapper.toEntity(dto);
        survey.setCreatedBy(user);
        return surveyMapper.toDetailView(surveyRepository.save(survey));
    }

    @Transactional
    public SurveyListView changeStatus(Long id, StatusChange dto) {
        Survey survey = findOrThrow(id);

        if (dto.getStatus() == SurveyStatus.PUBLISHED && survey.getQuestions().isEmpty()) {
            throw new ValidationException("Cannot publish a survey with zero questions");
        }

        survey.setStatus(dto.getStatus());
        survey.setUpdatedAt(Instant.now());
        return surveyMapper.toListView(surveyRepository.save(survey));
    }

    @Transactional
    public QuestionView addQuestion(Long surveyId, QuestionCreate dto) {
        Survey survey = findOrThrow(surveyId);
        assertDraft(survey);

        Question question = questionMapper.toEntity(dto);
        question.setSurvey(survey);

        // Wire up options bidirectionally
        if (question.getOptions() != null) {
            question.getOptions().forEach(opt -> opt.setQuestion(question));
        }

        // Validate: choice questions must have options
        if (isChoiceType(question.getType()) &&
            (question.getOptions() == null || question.getOptions().isEmpty())) {
            throw new ValidationException("Choice questions must have at least one option");
        }

        survey.getQuestions().add(question);
        surveyRepository.save(survey);
        return questionMapper.toView(question);
    }

    private void assertDraft(Survey survey) {
        if (survey.getStatus() != SurveyStatus.DRAFT) {
            throw new ValidationException("Can only modify questions on DRAFT surveys");
        }
    }
}
```

### 6.7 Error Handling

```java
@RestControllerAdvice
public class GlobalExceptionHandler {

    @ExceptionHandler(ResourceNotFoundException.class)
    @ResponseStatus(HttpStatus.NOT_FOUND)
    public ErrorResponse handleNotFound(ResourceNotFoundException ex) {
        return new ErrorResponse(404, ex.getMessage());
    }

    @ExceptionHandler(ValidationException.class)
    @ResponseStatus(HttpStatus.BAD_REQUEST)
    public ErrorResponse handleValidation(ValidationException ex) {
        return new ErrorResponse(400, ex.getMessage());
    }

    @ExceptionHandler(DuplicateSubmissionException.class)
    @ResponseStatus(HttpStatus.CONFLICT)
    public ErrorResponse handleDuplicate(DuplicateSubmissionException ex) {
        return new ErrorResponse(409, "You have already submitted this survey");
    }

    @ExceptionHandler(MethodArgumentNotValidException.class)
    @ResponseStatus(HttpStatus.BAD_REQUEST)
    public ErrorResponse handleBeanValidation(MethodArgumentNotValidException ex) {
        Map<String, String> errors = new LinkedHashMap<>();
        ex.getBindingResult().getFieldErrors()
            .forEach(e -> errors.put(e.getField(), e.getDefaultMessage()));
        return new ErrorResponse(400, "Validation failed", errors);
    }

    @ExceptionHandler(DataIntegrityViolationException.class)
    @ResponseStatus(HttpStatus.CONFLICT)
    public ErrorResponse handleConstraintViolation(DataIntegrityViolationException ex) {
        return new ErrorResponse(409, "Data conflict — possible duplicate");
    }

    @ExceptionHandler(AccessDeniedException.class)
    @ResponseStatus(HttpStatus.FORBIDDEN)
    public ErrorResponse handleForbidden(AccessDeniedException ex) {
        return new ErrorResponse(403, "Access denied");
    }

    @ExceptionHandler(Exception.class)
    @ResponseStatus(HttpStatus.INTERNAL_SERVER_ERROR)
    public ErrorResponse handleGeneral(Exception ex) {
        log.error("Unhandled exception", ex);
        return new ErrorResponse(500, "Internal server error");
    }
}

public record ErrorResponse(int status, String message, Map<String, String> fieldErrors) {
    public ErrorResponse(int status, String message) {
        this(status, message, null);
    }
}
```

### 6.8 DTO Validation Examples

```java
public record RegisterRequest(
    @NotBlank @Size(min = 3, max = 50) String username,
    @NotBlank @Email String email,
    @NotBlank @Size(min = 8, max = 100) String password
) {}

public record LoginRequest(
    @NotBlank String username,
    @NotBlank String password
) {}

public record SurveyCreate(
    @NotBlank @Size(max = 255) String title,
    @Size(max = 2000) String description
) {}

public record QuestionCreate(
    @NotBlank @Size(max = 1000) String text,
    @NotNull QuestionType type,
    boolean required,
    int sortOrder,
    @Valid List<OptionCreate> options
) {}

public record OptionCreate(
    @NotBlank @Size(max = 500) String text,
    int sortOrder
) {}

public record SubmissionCreate(
    @NotEmpty @Valid List<AnswerCreate> answers
) {}

public record AnswerCreate(
    @NotNull Long questionId,
    String textValue,
    List<Long> selectedOptionIds
) {}
```

### 6.9 Testing Strategy

**Unit tests (JUnit 5 + Mockito)**:

| Test class | Key test cases |
|------------|---------------|
| `SurveyServiceTest` | Create survey; update survey; change status to PUBLISHED (succeeds with questions, fails with zero questions); delete survey; add question to DRAFT (ok) vs PUBLISHED (fails) |
| `SubmissionServiceTest` | Submit valid answers; reject duplicate submission; reject submission to non-PUBLISHED survey; validate required questions are answered; validate choice answers reference valid option IDs |
| `AuthServiceTest` | Register new user; reject duplicate username; reject duplicate email; login success; login with wrong password |
| `ResultServiceTest` | Aggregate choice results; aggregate text responses; snapshot computation |

**Integration tests (Spring Boot Test + MockMvc)**:

| Test class | Key test cases |
|------------|---------------|
| `AuthControllerIT` | Full register+login flow; invalid input returns 400; duplicate username returns 409 |
| `AdminSurveyControllerIT` | CRUD with JWT; non-admin gets 403; pagination works; status change lifecycle |
| `SurveyControllerIT` | List only PUBLISHED; submit survey; duplicate submission returns 409; survey detail includes questions |

```java
@SpringBootTest
@AutoConfigureMockMvc
class AuthControllerIT {

    @Autowired MockMvc mockMvc;
    @Autowired ObjectMapper objectMapper;

    @Test
    void register_validInput_returns201() throws Exception {
        var request = new RegisterRequest("testuser", "test@test.com", "password123");
        mockMvc.perform(post("/api/auth/register")
                .contentType(APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(request)))
            .andExpect(status().isCreated())
            .andExpect(jsonPath("$.token").isNotEmpty())
            .andExpect(jsonPath("$.username").value("testuser"));
    }

    @Test
    void register_duplicateUsername_returns409() throws Exception {
        // register first user, then register with same username
        // ...
        mockMvc.perform(post("/api/auth/register")
                .contentType(APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(duplicate)))
            .andExpect(status().isConflict());
    }
}
```

---

## 7. Frontend Structure & Component Plan

### 7.1 Project Structure

```
survey-frontend/
├── index.html
├── vite.config.js
├── package.json
├── src/
│   ├── main.js
│   ├── App.vue
│   ├── router/
│   │   └── index.js
│   ├── stores/
│   │   ├── auth.js           # Pinia auth store
│   │   └── notification.js   # Pinia toast store
│   ├── api/
│   │   ├── axios.js          # Axios instance + interceptors
│   │   ├── auth.js           # login, register, me
│   │   ├── surveys.js        # user survey endpoints
│   │   └── admin.js          # admin endpoints
│   ├── composables/
│   │   └── useAuth.js        # convenience wrapper around auth store
│   ├── layouts/
│   │   ├── DefaultLayout.vue # navbar + main content slot
│   │   └── AdminLayout.vue   # admin sidebar + content
│   ├── views/
│   │   ├── auth/
│   │   │   ├── LoginView.vue
│   │   │   └── RegisterView.vue
│   │   ├── user/
│   │   │   ├── SurveyListView.vue
│   │   │   ├── SurveyTakeView.vue
│   │   │   └── MySubmissionsView.vue
│   │   └── admin/
│   │       ├── AdminDashboard.vue
│   │       ├── AdminSurveyList.vue
│   │       ├── SurveyEditorView.vue
│   │       └── SurveyResultsView.vue
│   └── components/
│       ├── common/
│       │   ├── AppNavbar.vue
│       │   ├── LoadingSpinner.vue
│       │   └── EmptyState.vue
│       ├── survey/
│       │   ├── SurveyCard.vue
│       │   ├── QuestionRenderer.vue      # renders question by type (take mode)
│       │   ├── SingleChoiceInput.vue
│       │   ├── MultipleChoiceInput.vue
│       │   └── FreeTextInput.vue
│       ├── builder/
│       │   ├── QuestionEditor.vue        # edit a single question
│       │   ├── OptionEditor.vue          # edit options for a choice question
│       │   └── QuestionTypeSelector.vue
│       └── results/
│           ├── ResultsOverview.vue
│           ├── ChoiceResultChart.vue      # bar chart for option counts
│           └── TextResponseList.vue       # paginated text answers
```

### 7.2 Router

```js
// src/router/index.js
import { createRouter, createWebHistory } from 'vue-router'
import { useAuthStore } from '@/stores/auth'

const routes = [
  {
    path: '/login',
    name: 'Login',
    component: () => import('@/views/auth/LoginView.vue'),
    meta: { guest: true }
  },
  {
    path: '/register',
    name: 'Register',
    component: () => import('@/views/auth/RegisterView.vue'),
    meta: { guest: true }
  },
  {
    path: '/surveys',
    name: 'Surveys',
    component: () => import('@/views/user/SurveyListView.vue'),
    meta: { requiresAuth: true }
  },
  {
    path: '/surveys/:id',
    name: 'TakeSurvey',
    component: () => import('@/views/user/SurveyTakeView.vue'),
    meta: { requiresAuth: true }
  },
  {
    path: '/my-submissions',
    name: 'MySubmissions',
    component: () => import('@/views/user/MySubmissionsView.vue'),
    meta: { requiresAuth: true }
  },
  {
    path: '/admin',
    meta: { requiresAuth: true, requiresAdmin: true },
    children: [
      {
        path: '',
        name: 'AdminDashboard',
        component: () => import('@/views/admin/AdminDashboard.vue')
      },
      {
        path: 'surveys',
        name: 'AdminSurveys',
        component: () => import('@/views/admin/AdminSurveyList.vue')
      },
      {
        path: 'surveys/:id/edit',
        name: 'SurveyEditor',
        component: () => import('@/views/admin/SurveyEditorView.vue')
      },
      {
        path: 'surveys/:id/results',
        name: 'SurveyResults',
        component: () => import('@/views/admin/SurveyResultsView.vue')
      }
    ]
  },
  { path: '/', redirect: '/surveys' }
]

const router = createRouter({
  history: createWebHistory(),
  routes
})

router.beforeEach((to, from, next) => {
  const auth = useAuthStore()

  if (to.meta.requiresAuth && !auth.isLoggedIn) {
    return next({ name: 'Login', query: { redirect: to.fullPath } })
  }
  if (to.meta.requiresAdmin && !auth.isAdmin) {
    return next({ name: 'Surveys' })
  }
  if (to.meta.guest && auth.isLoggedIn) {
    return next({ name: 'Surveys' })
  }
  next()
})

export default router
```

### 7.3 Pinia Auth Store

```js
// src/stores/auth.js
import { defineStore } from 'pinia'
import { ref, computed } from 'vue'
import { authApi } from '@/api/auth'
import router from '@/router'

export const useAuthStore = defineStore('auth', () => {
  const token = ref(localStorage.getItem('token') || null)
  const user = ref(null)

  const isLoggedIn = computed(() => !!token.value)
  const isAdmin = computed(() => user.value?.role === 'ADMIN')

  async function login(credentials) {
    const response = await authApi.login(credentials)
    token.value = response.data.token
    localStorage.setItem('token', response.data.token)
    user.value = {
      username: response.data.username,
      role: response.data.role
    }
  }

  async function register(data) {
    const response = await authApi.register(data)
    token.value = response.data.token
    localStorage.setItem('token', response.data.token)
    user.value = {
      username: response.data.username,
      role: response.data.role
    }
  }

  async function fetchMe() {
    if (!token.value) return
    try {
      const response = await authApi.me()
      user.value = response.data
    } catch {
      logout()
    }
  }

  function logout() {
    token.value = null
    user.value = null
    localStorage.removeItem('token')
    router.push({ name: 'Login' })
  }

  return { token, user, isLoggedIn, isAdmin, login, register, fetchMe, logout }
})
```

### 7.4 Axios Instance

```js
// src/api/axios.js
import axios from 'axios'
import { useAuthStore } from '@/stores/auth'
import router from '@/router'

const api = axios.create({
  baseURL: import.meta.env.VITE_API_URL || 'http://localhost:8080/api',
  headers: { 'Content-Type': 'application/json' }
})

api.interceptors.request.use(config => {
  const auth = useAuthStore()
  if (auth.token) {
    config.headers.Authorization = `Bearer ${auth.token}`
  }
  return config
})

api.interceptors.response.use(
  response => response,
  error => {
    if (error.response?.status === 401) {
      const auth = useAuthStore()
      auth.logout()
      router.push({ name: 'Login' })
    }
    return Promise.reject(error)
  }
)

export default api
```

### 7.5 Key Component Sketches

**SurveyTakeView.vue** (simplified):
```vue
<template>
  <DefaultLayout>
    <div class="max-w-3xl mx-auto p-4" v-if="survey">
      <h1 class="text-2xl font-bold mb-2">{{ survey.title }}</h1>
      <p class="text-gray-600 mb-6">{{ survey.description }}</p>

      <div v-if="survey.alreadySubmitted" class="p-4 bg-green-50 rounded">
        You have already submitted this survey.
      </div>

      <form v-else @submit.prevent="handleSubmit">
        <!-- Progress bar -->
        <ProgressBar :value="progressPercent" class="mb-6" />

        <div v-for="(question, idx) in survey.questions" :key="question.id"
             class="mb-8 p-4 border rounded">
          <h3 class="font-medium mb-2">
            {{ idx + 1 }}. {{ question.text }}
            <span v-if="question.required" class="text-red-500">*</span>
          </h3>

          <QuestionRenderer
            :question="question"
            v-model="answers[question.id]"
            :error="errors[question.id]"
          />
        </div>

        <Button type="submit" label="Submit" :loading="submitting" />
      </form>
    </div>
    <LoadingSpinner v-else />
  </DefaultLayout>
</template>

<script setup>
import { ref, computed, onMounted } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import { surveyApi } from '@/api/surveys'
import { useToast } from 'primevue/usetoast'

const route = useRoute()
const router = useRouter()
const toast = useToast()

const survey = ref(null)
const answers = ref({})        // { questionId: value }
const errors = ref({})
const submitting = ref(false)

const progressPercent = computed(() => {
  if (!survey.value) return 0
  const total = survey.value.questions.length
  const answered = Object.values(answers.value).filter(v =>
    v !== null && v !== '' && (!Array.isArray(v) || v.length > 0)
  ).length
  return Math.round((answered / total) * 100)
})

onMounted(async () => {
  survey.value = (await surveyApi.get(route.params.id)).data
})

async function handleSubmit() {
  errors.value = {}
  // Client-side validation
  for (const q of survey.value.questions) {
    if (q.required && !isAnswered(q.id, q.type)) {
      errors.value[q.id] = 'This question is required'
    }
  }
  if (Object.keys(errors.value).length > 0) return

  submitting.value = true
  try {
    const payload = buildSubmissionPayload()
    await surveyApi.submit(route.params.id, payload)
    toast.add({ severity: 'success', summary: 'Submitted!', life: 3000 })
    router.push({ name: 'Surveys' })
  } catch (err) {
    if (err.response?.status === 409) {
      toast.add({ severity: 'warn', summary: 'Already submitted', life: 3000 })
    } else {
      toast.add({ severity: 'error', summary: 'Submission failed', life: 3000 })
    }
  } finally {
    submitting.value = false
  }
}
</script>
```

**QuestionRenderer.vue**:
```vue
<template>
  <SingleChoiceInput v-if="question.type === 'SINGLE_CHOICE'"
    :options="question.options" :modelValue="modelValue"
    @update:modelValue="$emit('update:modelValue', $event)" />

  <MultipleChoiceInput v-else-if="question.type === 'MULTIPLE_CHOICE'"
    :options="question.options" :modelValue="modelValue"
    @update:modelValue="$emit('update:modelValue', $event)" />

  <Textarea v-else
    :modelValue="modelValue"
    @update:modelValue="$emit('update:modelValue', $event)"
    rows="3" class="w-full" />

  <small v-if="error" class="text-red-500">{{ error }}</small>
</template>

<script setup>
defineProps({
  question: Object,
  modelValue: [String, Number, Array],
  error: String
})
defineEmits(['update:modelValue'])
</script>
```

**ChoiceResultChart.vue**:
```vue
<template>
  <Chart type="bar" :data="chartData" :options="chartOptions" class="h-64" />
</template>

<script setup>
import { computed } from 'vue'

const props = defineProps({
  optionResults: Array  // [{ optionText, count, percentage }]
})

const chartData = computed(() => ({
  labels: props.optionResults.map(o => o.optionText),
  datasets: [{
    label: 'Responses',
    data: props.optionResults.map(o => o.count),
    backgroundColor: '#6366f1'
  }]
}))

const chartOptions = {
  responsive: true,
  maintainAspectRatio: false,
  plugins: { legend: { display: false } },
  scales: { y: { beginAtZero: true, ticks: { stepSize: 1 } } }
}
</script>
```

---

## 8. Running Locally

### Option A: Without Docker (Simplest)

**Prerequisites**: Java 21, Node 18+

**Backend**:
```bash
cd survey-backend
./mvnw spring-boot:run
# Runs on http://localhost:8080
# Swagger UI: http://localhost:8080/swagger-ui.html
# H2 Console: http://localhost:8080/h2-console (JDBC URL: jdbc:h2:file:./data/surveydb)
```

`application.yml`:
```yaml
spring:
  datasource:
    url: jdbc:h2:file:./data/surveydb
    driver-class-name: org.h2.Driver
    username: sa
    password:
  jpa:
    hibernate:
      ddl-auto: update
    show-sql: false
  h2:
    console:
      enabled: true
      path: /h2-console

app:
  jwt:
    secret: a-256-bit-secret-key-for-development-only-change-in-production
    expiration-ms: 86400000  # 24 hours

server:
  port: 8080
```

**Frontend**:
```bash
cd survey-frontend
npm install
npm run dev
# Runs on http://localhost:5173
# API proxy or CORS configured to talk to :8080
```

`vite.config.js`:
```js
import { defineConfig } from 'vite'
import vue from '@vitejs/plugin-vue'
import { fileURLToPath, URL } from 'node:url'

export default defineConfig({
  plugins: [vue()],
  resolve: {
    alias: {
      '@': fileURLToPath(new URL('./src', import.meta.url))
    }
  },
  server: {
    port: 5173,
    proxy: {
      '/api': {
        target: 'http://localhost:8080',
        changeOrigin: true
      }
    }
  }
})
```

With the Vite proxy, the frontend can call `/api/...` directly without CORS issues in development. The CORS config on the backend is a fallback for when the proxy isn't used.

### Option B: Docker Compose

**`docker-compose.yml`**:
```yaml
version: '3.8'
services:
  backend:
    build:
      context: ./survey-backend
      dockerfile: Dockerfile
    ports:
      - "8080:8080"
    volumes:
      - h2-data:/app/data
    environment:
      - SPRING_DATASOURCE_URL=jdbc:h2:file:/app/data/surveydb
      - APP_JWT_SECRET=change-me-in-production

  frontend:
    build:
      context: ./survey-frontend
      dockerfile: Dockerfile
    ports:
      - "80:80"
    depends_on:
      - backend

volumes:
  h2-data:
```

**`survey-backend/Dockerfile`**:
```dockerfile
FROM eclipse-temurin:21-jdk-alpine AS build
WORKDIR /app
COPY mvnw pom.xml ./
COPY .mvn .mvn
RUN ./mvnw dependency:resolve
COPY src src
RUN ./mvnw package -DskipTests

FROM eclipse-temurin:21-jre-alpine
WORKDIR /app
COPY --from=build /app/target/*.jar app.jar
EXPOSE 8080
ENTRYPOINT ["java", "-jar", "app.jar"]
```

**`survey-frontend/Dockerfile`**:
```dockerfile
FROM node:18-alpine AS build
WORKDIR /app
COPY package*.json ./
RUN npm ci
COPY . .
RUN npm run build

FROM nginx:alpine
COPY --from=build /app/dist /usr/share/nginx/html
COPY nginx.conf /etc/nginx/conf.d/default.conf
EXPOSE 80
```

**`survey-frontend/nginx.conf`**:
```nginx
server {
    listen 80;

    location / {
        root /usr/share/nginx/html;
        index index.html;
        try_files $uri $uri/ /index.html;  # SPA fallback
    }

    location /api/ {
        proxy_pass http://backend:8080;
        proxy_set_header Host $host;
        proxy_set_header X-Real-IP $remote_addr;
    }
}
```

### Seed Data

Add an `ApplicationRunner` to create a default admin:

```java
@Component
public class DataSeeder implements ApplicationRunner {

    private final UserRepository userRepository;
    private final PasswordEncoder passwordEncoder;

    @Override
    public void run(ApplicationArguments args) {
        if (userRepository.findByUsername("admin").isEmpty()) {
            User admin = new User();
            admin.setUsername("admin");
            admin.setEmail("admin@survey.app");
            admin.setPassword(passwordEncoder.encode("admin123"));
            admin.setRole(Role.ADMIN);
            userRepository.save(admin);
        }
    }
}
```

Default credentials: `admin / admin123`

---

## 9. Summary of Key Design Decisions

| Decision | Choice | Rationale |
|----------|--------|-----------|
| Database | H2 file-based | Persists across restarts, zero config, single JAR |
| Auth | JWT (stateless) | No session store, clean SPA integration |
| UI Framework | PrimeVue | Rich form components, built-in Chart.js, toast, data tables |
| Async | Spring @Async | Result snapshot precomputation; no Kafka overhead |
| Mapping | MapStruct | Compile-time, type-safe, zero reflection overhead |
| N+1 prevention | @EntityGraph + JPQL projections | Explicit fetch strategy per use case |
| Unique submission | DB constraint + service check | Two layers: fast check + DB guarantee for races |
| Frontend state | Pinia | Official Vue 3 state management, simple API |
| API docs | SpringDoc OpenAPI | Auto-generated Swagger UI from annotations |
| Error handling | @ControllerAdvice | Consistent error format, no stack trace leaks |
