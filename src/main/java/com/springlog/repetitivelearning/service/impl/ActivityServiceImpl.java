package com.springlog.repetitivelearning.service.impl;


import static com.springlog.repetitivelearning.service.helper.VisibilityValidator.visibilityPublicValidator;
import static com.springlog.repetitivelearning.service.helper.paging.PagingHelper.buildPagingSetup;

import com.springlog.repetitivelearning.domain.ActivityAuditLog;
import com.springlog.repetitivelearning.domain.LearningActivity;
import com.springlog.repetitivelearning.domain.User;
import com.springlog.repetitivelearning.domain.type.ActionCategory;
import com.springlog.repetitivelearning.domain.type.Visibility;
import com.springlog.repetitivelearning.dto.request.AddTagsRequest;
import com.springlog.repetitivelearning.dto.request.ChangeTitleRequest;
import com.springlog.repetitivelearning.dto.request.CreateActivityRequest;
import com.springlog.repetitivelearning.dto.request.IncreaseMinutesRequest;
import com.springlog.repetitivelearning.dto.request.PagingRequest;
import com.springlog.repetitivelearning.dto.request.SearchRequest;
import com.springlog.repetitivelearning.dto.response.ActivityResponse;
import com.springlog.repetitivelearning.dto.response.PageResponse;
import com.springlog.repetitivelearning.dto.response.SliceResponse;
import com.springlog.repetitivelearning.exception.ActivityNotFoundException;
import com.springlog.repetitivelearning.exception.BusinessException;
import com.springlog.repetitivelearning.exception.ErrorCode;
import com.springlog.repetitivelearning.exception.ForbiddenException;
import com.springlog.repetitivelearning.exception.OwnerNotFoundException;
import com.springlog.repetitivelearning.repository.ActivityRepository;
import com.springlog.repetitivelearning.repository.AuditLogRepository;
import com.springlog.repetitivelearning.repository.UserRepository;
import com.springlog.repetitivelearning.security.LoginUser;
import com.springlog.repetitivelearning.service.ActivityService;
import com.springlog.repetitivelearning.service.file.FileStorage;
import com.springlog.repetitivelearning.service.helper.paging.PagingSetup;
import io.micrometer.core.instrument.Counter;
import io.micrometer.core.instrument.MeterRegistry;
import io.micrometer.core.instrument.Timer;
import java.util.HashSet;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Slice;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.multipart.MultipartFile;

@Slf4j
@Service
@Transactional(readOnly = true)
@RequiredArgsConstructor
public class ActivityServiceImpl implements ActivityService {

  private final ActivityRepository activityRepository;
  private final UserRepository userRepository;
  private final FileStorage fileStorage;
  private final AuditLogRepository auditLogRepository;
  private final MeterRegistry meterRegistry;

  @Override
  @Transactional
  public ActivityResponse createActivity(CreateActivityRequest request,
      MultipartFile file, Long ownerId) {

    Timer.Sample sample = Timer.start(meterRegistry);
    User owner = userRepository.findById(ownerId).orElseThrow(
        () -> new OwnerNotFoundException(ownerId)
    );

    LearningActivity activity = new LearningActivity(request.title(), request.minutes(),
        request.studiedOn(), request.visibility(), request.category(),
        request.instructorName(), request.completionRate(), request.bookTitle());
    activity.assignOwner(owner);

    if(file != null &&  !file.isEmpty()) {
      String savedFile = fileStorage.saveFile(file);
      activity.attachmentFile(savedFile);
    }

    LearningActivity saved = activityRepository.save(activity);

    //감사
    recordAuditLog(ActionCategory.CREATE, "활동 생성",  saved);

    //로그
    log.info("활동 생성 완료 id: {}, category: {}", saved.getId(), saved.getCategory());

    Counter.builder("sprintlog.activity.created")
        .description("생성된 활동 수")
        .tag("category", saved.getCategory().name())
        .register(meterRegistry)
        .increment();

    sample.stop(Timer.builder("sprintlog.activity.create.duration")
        .description("활동 생성 처리 시간")
        .register(meterRegistry));

    return ActivityResponse.from(saved);
  }

  @Override
  public ActivityResponse getActivity(Long activityId, LoginUser loginUser) {

    LearningActivity activity = activityRepository.findById(activityId)
        .orElseThrow(() -> new ActivityNotFoundException(activityId)
    );

    validateCanView(activity,  loginUser);

    return ActivityResponse.from(activity);
  }

  @Override
  public List<ActivityResponse> getActivitiesByOwnerId(Long ownerId, LoginUser loginUser) {

    List<LearningActivity> activities;

    if(loginUser.isAdmin() || ownerId.equals(loginUser.userId())) {
      activities = activityRepository.findByOwnerId(ownerId);
    }else{
      activities = activityRepository.findByOwnerIdAndVisibility(ownerId, Visibility.PUBLIC);
    }

    return activities.stream()
        .map(ActivityResponse::from).toList();
  }

  @Override
  @Transactional
  public ActivityResponse addTags(
      Long activityId, AddTagsRequest request, LoginUser loginUser) {
    LearningActivity activity = activityRepository.findById(activityId)
        .orElseThrow(() -> new ActivityNotFoundException(activityId));

    validateOwnerOrAdmin(activity, loginUser);

    Set<String> beforeAddTags = new HashSet<>(activity.getTags());

    request.tags().forEach(activity::addTag);

    Set<String> afterAddTags = new HashSet<>(activity.getTags());
    afterAddTags.removeAll(beforeAddTags);

    LearningActivity saved = activityRepository.save(activity);

    //감사
    recordAuditLog(ActionCategory.UPDATE,
        "태그추가"
                 +"\n추가 전 태그: " + beforeAddTags
                 +"\n추가 태그: " + afterAddTags, saved);
    //로그
    log.info("태그 추가 완료 id: {}, 추가된 태그: {}", activityId, afterAddTags);

    return ActivityResponse.from(saved);
  }

  @Override
  public boolean tagExistence(Long activityId, String tag, LoginUser loginUser) {

    LearningActivity activity = activityRepository.findById(activityId).orElseThrow(
        () -> new ActivityNotFoundException(activityId)
    );

    validateCanView(activity, loginUser);

    boolean hasTag = activity.hasTag(tag);

    return hasTag;
  }

  @Override
  @Transactional
  public void deleteTag(Long activityId, String tag, LoginUser loginUser) {

    LearningActivity activity = activityRepository.findById(activityId).orElseThrow(
        () -> new ActivityNotFoundException(activityId)
    );

    validateOwnerOrAdmin(activity, loginUser);

    Set<String> beforeDeleteTags = new HashSet<>(activity.getTags());

    boolean removeTag = activity.removeTag(tag);

    Set<String> afterDeleteTags = new HashSet<>(activity.getTags());
    List<String> deletedTagList = beforeDeleteTags.stream()
        .filter(t -> !afterDeleteTags.contains(t))
        .toList();

    if(removeTag) {
      //감사
      recordAuditLog(ActionCategory.UPDATE,
          "태그 삭재"
                   +"\n삭재 전 태그: " + beforeDeleteTags
                   +"\n삭재 된 태그: " + deletedTagList, activity);
      //로그
      log.info("태그 삭제 완료 id: {}, 삭제된 태그: {}", activityId, deletedTagList);
    }
  }

  @Override
  public PageResponse getAllPublicActivitiesByPage(PagingRequest request) {
    PagingSetup pagingSetup = buildPagingSetup(request);

    Page<LearningActivity> activities = activityRepository.findByVisibility(
        pagingSetup.visibility(), pagingSetup.pageable());

    Page<ActivityResponse> activitiesPage = activities.map(ActivityResponse::from);

    return PageResponse.of(activitiesPage, pagingSetup.adjustedMessage());

  }

  @Override
  public SliceResponse getAllPublicActivitiesBySlice(PagingRequest response) {

    PagingSetup pagingSetup = buildPagingSetup(response);

    Slice<LearningActivity> activities = activityRepository.findAllByVisibility(
        pagingSetup.visibility(), pagingSetup.pageable());

    Slice<ActivityResponse> activitiesSlice = activities.map(ActivityResponse::from);
    boolean hasNext = activitiesSlice.hasNext();

    return SliceResponse.of(activitiesSlice, pagingSetup.adjustedMessage(), hasNext);

  }

  @Override
  public List<ActivityResponse> getAllPublicActivities(SearchRequest searchRequest) {

    Visibility visibility = visibilityPublicValidator(searchRequest.visibility());

    if(searchRequest.category()!= null){
      List<LearningActivity> activities = activityRepository.findByCategoryAndVisibility(
          searchRequest.category(), visibility);
      return activities.stream().map(ActivityResponse::from).toList();
    }
    if(searchRequest.titleKeyword()!= null && !searchRequest.titleKeyword().isBlank()){
      List<LearningActivity> activities =
          activityRepository.findByTitleContainingIgnoreCaseAndVisibility(
          searchRequest.titleKeyword(), visibility);
      return activities.stream().map(ActivityResponse::from).toList();
    }
    if(searchRequest.minMinutes() != null){
      List<LearningActivity> activities =
          activityRepository.findByMinutesGreaterThanEqualAndVisibility(
          searchRequest.minMinutes(), visibility);
      return activities.stream().map(ActivityResponse::from).toList();
    }

    return activityRepository.findByVisibility(visibility).stream()
        .map(ActivityResponse::from).toList();
  }

  @Override
  @Transactional
  public ActivityResponse changeTitle(
      Long activityId, ChangeTitleRequest request, LoginUser loginUser) {
    LearningActivity activity = activityRepository.findById(activityId)
        .orElseThrow(() -> new ActivityNotFoundException(activityId));

    validateOwnerOrAdmin(activity, loginUser);

    String beforeChangeTitle = activity.getTitle();

    activity.changeTitle(request.title());
    LearningActivity saved = activityRepository.save(activity);

    //감사
    recordAuditLog(ActionCategory.UPDATE,
        "활동 재목 변경"
                 +"\n변경 전 title: " + beforeChangeTitle
                 +"\n변경 후 title: " + saved.getTitle(), saved);
    //로그
    log.info("활동 제목 변경 완료 id: {}", activityId);

    return ActivityResponse.from(saved);
  }

  @Override
  @Transactional
  public ActivityResponse increaseMinutes(
      Long activityId, IncreaseMinutesRequest request, LoginUser loginUser) {
    LearningActivity activity = activityRepository.findById(activityId)
        .orElseThrow(() -> new ActivityNotFoundException(activityId));

    validateOwnerOrAdmin(activity, loginUser);

    int beforeIncreaseMinutes = activity.getMinutes();

    activity.increaseMinutes(request.minutes());
    LearningActivity saved = activityRepository.save(activity);

    //감사
    recordAuditLog(ActionCategory.UPDATE,
        "학습시간 증가"
                +"\n증가 전 학습 시간: " + beforeIncreaseMinutes
                +"\n증가 학습 시간: " + request.minutes()
                +"\n현재 학습 시간: " + saved.getMinutes(), saved);

    //로그
    log.info("학습 시간 증가 완료 id: {}, 증가: {}분, 현재: {}분",
        activityId, request.minutes(), saved.getMinutes());

    return ActivityResponse.from(saved);
  }

  @Override
  @Transactional
  public ActivityResponse changeToPublic(Long activityId, LoginUser loginUser) {
    LearningActivity activity = activityRepository.findById(activityId)
        .orElseThrow(() -> new ActivityNotFoundException(activityId));

    validateOwnerOrAdmin(activity, loginUser);

    Visibility beforeChangeToPublic = activity.getVisibility();

   activity.changeToPublic();
    LearningActivity saved = activityRepository.save(activity);

    //감사
    recordAuditLog(ActionCategory.UPDATE,
        "공개 활동으로 변경"
                  +"\n기존 공개여부: " + beforeChangeToPublic
                  +"\n현재 공개여부: " +  saved.getVisibility(), saved);
    //로그
    log.info("활동 공개 전환 완료 id: {}", activityId);

    return ActivityResponse.from(saved);
  }

  @Override
  @Transactional
  public ActivityResponse changeToPrivate(Long activityId, LoginUser loginUser) {
    LearningActivity activity = activityRepository.findById(activityId)
        .orElseThrow(() -> new ActivityNotFoundException(activityId));

    validateOwnerOrAdmin(activity, loginUser);

    Visibility beforeChangeToPrivate = activity.getVisibility();

    activity.changeToPrivate();
    LearningActivity saved = activityRepository.save(activity);

    //감사
    recordAuditLog(ActionCategory.UPDATE,
    "비공개 활동으로 변경"
            +"\n변경 전 공개 여부: " + beforeChangeToPrivate
            +"\n변경 후 공개 여부: " +  saved.getVisibility(), saved);

    //로그
    log.info("활동 비공개 전환 완료 id: {}", activityId);

    return ActivityResponse.from(saved);
  }

  @Override
  @Transactional
  public void deleteActivity(Long activityId, LoginUser loginUser) {
    LearningActivity activity = activityRepository.findById(activityId)
        .orElseThrow(() -> new ActivityNotFoundException(activityId));

    validateOwnerOrAdmin(activity, loginUser);

    String attachmentFile = activity.getAttachmentFile();
    fileStorage.deleteFile(attachmentFile);

    //감사
    recordAuditLog(ActionCategory.DELETE,
        "활동 삭재", activity);

    activityRepository.delete(activity);

    //로그
    log.info("활동 삭제 완료 id: {} ", activityId);
  }

  @Override
  public Optional<String> findAttachmentUrl(Long activityId, LoginUser loginUser) {
    return getStoredFileName(activityId, loginUser).map(fileStorage::getFileUrl);
  }

  @Override
  public Optional<String> findDownloadUrl(Long activityId, LoginUser loginUser) {
    return getStoredFileName(activityId, loginUser).map(fileStorage::getDownloadUrl);
  }

  // 활동 열람 권한 검사 헬퍼 (첨부, 상세 조회, 태그 조회 공통)
  private void validateCanView(LearningActivity activity, LoginUser loginUser) {
    if(activity.getVisibility() == Visibility.PUBLIC){
      return;
    }
    if(loginUser.isAnonymous()) {
      throw new BusinessException(ErrorCode.UNAUTHORIZED);
    }
    validateOwnerOrAdmin(activity, loginUser);
  }

  //권한 검사 메서드 헬퍼
  private void validateOwnerOrAdmin(LearningActivity activity, LoginUser loginUser) {
    if (loginUser.isAdmin() || activity.isOwnedBy(loginUser.userId())) {
      return;
    }
    throw new ForbiddenException("해당 활동에 대한 권한이 없습니다.");
  }

  //파일명 반환하는 헬퍼
  private Optional<String> getStoredFileName(Long activityId, LoginUser loginUser) {
    LearningActivity activity = activityRepository.findById(activityId)
        .orElseThrow(() -> new ActivityNotFoundException(activityId));

    validateCanView(activity, loginUser);

    String attachmentFile = activity.getAttachmentFile();

    if(attachmentFile == null ||  attachmentFile.isBlank()){
      return Optional.empty();
    }
    return Optional.of(attachmentFile);

  }

  //Audit 공통 템플릿 헬퍼메드
  private void recordAuditLog(ActionCategory actionCategory,
      String description, LearningActivity activity ) {

    String detail = description
        +"\n활동 title: " + activity.getTitle()
        +"\n활동 id: " + activity.getId()
        +"\n활동 category: " + activity.getCategory();
    Long ownerId = activity.getOwner().getId();

    auditLogRepository.save(new ActivityAuditLog(actionCategory, detail, ownerId));
  }

}
