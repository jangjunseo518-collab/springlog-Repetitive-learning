package com.springlog.repetitivelearning.exception;

import lombok.Getter;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;

@Getter
@RequiredArgsConstructor
public enum ErrorCode {

  //Activity
  ACTIVITY_NOT_FOUND("A001", HttpStatus.NOT_FOUND, "활동을 찾을 수 없습니다."),
  VISIBILITY_NOT_PUBLIC("A002", HttpStatus.BAD_REQUEST, "공개 활동 조회로는 공개 활동만 조회가 가능합니다."),
  INVALID_ACTIVITY_INPUT("A003", HttpStatus.BAD_REQUEST, "활동 입력값이 올바르지 않습니다."),
  INVALID_TAG("A004", HttpStatus.BAD_REQUEST, "태그가 올바르지 않습니다."),


  //Owner 예외코드
  OWNER_NOT_FOUND("U001", HttpStatus.NOT_FOUND, "유저를 찾을 수 없습니다."),
  INVALID_OWNER_INPUT("U002", HttpStatus.BAD_REQUEST, "사용자 입력값이 올바르지 않습니다."),
  EMAIL_ALREADY_EXISTS("U003", HttpStatus.CONFLICT, "이미 사용 중인 이메일입니다."),

  //Auth 예외코드(인증 인가권)
  UNAUTHORIZED("AU001", HttpStatus.UNAUTHORIZED, "인증이 필요합니다."),
  FORBIDDEN("AU002", HttpStatus.FORBIDDEN, "접근 권한이 없습니다."),

  // Paging 예외코드
  INVALID_SORT_FIELD("P001", HttpStatus.BAD_REQUEST, "정렬 기준이 올바르지 않습니다."),
  PAGE_VALIDATION_FAILURE("P002", HttpStatus.BAD_REQUEST, "페이지 요청값이 올바르지 않습니다."),

  // File 예외코드
  FILE_STORAGE_FAILED("F001", HttpStatus.INTERNAL_SERVER_ERROR, "파일 저장에 실패했습니다."),
  INVALID_FILE("F002", HttpStatus.BAD_REQUEST, "파일이 올바르지 않습니다."),

  // Common 예외코드
  INVALID_INPUT("C001", HttpStatus.BAD_REQUEST, "입력값이 올바르지 않습니다."),
  UNSUPPORTED_MEDIA_TYPE("C002", HttpStatus.UNSUPPORTED_MEDIA_TYPE, "지원하지 않는 요청 형식입니다."),
  RESOURCE_NOT_FOUND("C003", HttpStatus.NOT_FOUND, "요청한 경로를 찾을 수 없습니다."),
  INTERNAL_ERROR("C999", HttpStatus.INTERNAL_SERVER_ERROR, "서버에서 문제가 발생했습니다.");



  private final String code;
  private final HttpStatus httpStatus;
  private final String defaultMessage;
}
