package com.springlog.repetitivelearning.domain;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.junit.jupiter.api.Assertions.*;

import com.springlog.repetitivelearning.domain.type.ActivityCategory;
import com.springlog.repetitivelearning.domain.type.Visibility;
import com.springlog.repetitivelearning.exception.InvalidActivityException;
import com.springlog.repetitivelearning.exception.InvalidTagException;
import java.time.LocalDate;
import java.util.stream.IntStream;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.NullAndEmptySource;
import org.junit.jupiter.params.provider.NullSource;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.test.util.ReflectionTestUtils;

class LearningActivityTest {

  private LearningActivity activity;

  @BeforeEach
  void setUp() {
    activity = lecture("스프링 강의", 30);
  }

  private static LearningActivity lecture(String title, int minutes) {
    return new LearningActivity(title, minutes, null, Visibility.PUBLIC,
        ActivityCategory.LECTURE, "이강사", null, null);
  }

  @Nested
  @DisplayName("생성")
  class Creation {

    @Test
    @DisplayName("정상 값으로 만들면 필드가 정상적으로 담기고 제목의 앞뒤 공백은 제거된다.")
    void 정상_생성() {
      //given
      LearningActivity lecture = lecture(" 스프링 강의 ", 30);

      //when & then
      assertAll(
          () -> assertThat(lecture.getTitle()).isEqualTo("스프링 강의"),
          () -> assertThat(lecture.getMinutes()).isEqualTo(30),
          () -> assertThat(lecture.getCategory()).isEqualTo(ActivityCategory.LECTURE),
          () -> assertThat(lecture.getVisibility()).isEqualTo(Visibility.PUBLIC)
      );
    }

    @ParameterizedTest
    @NullAndEmptySource
    @ValueSource(strings = {"  ", "\t"})
    @DisplayName("제목이 null이거나 비어 있으면 예외")
    void 빈_제목_예외(String title) {
      // when & then
      assertThatThrownBy(
          () ->  lecture(title, 30)
      ).isInstanceOf(InvalidActivityException.class)
          .hasMessageContaining("제목");
    }

    @ParameterizedTest
    @ValueSource(ints = {0,-1})
    @DisplayName("학습 시간이 1분 미만이면 예외")
    void 잘못된_시간은_예외 (int minutes) {
      // when & then
      assertThatThrownBy(
          () -> lecture("제목", minutes)
      ).isInstanceOf(InvalidActivityException.class)
          .hasMessageContaining("1분");
    }

    @Test
    @DisplayName("학습 날짜가 미래이면 예외, 오늘 허용")
    void 미래_날짜_예와() {
      assertThatThrownBy(
          () -> new LearningActivity("제목", 30,
              LocalDate.now().plusDays(1), Visibility.PUBLIC,
              ActivityCategory.LECTURE,
              "이강사", null, null)
      ).isInstanceOf(InvalidActivityException.class)
          .hasMessageContaining("미래");

      LearningActivity toDay = new LearningActivity("제목", 30, LocalDate.now(),
          Visibility.PUBLIC,
          ActivityCategory.LECTURE,
          "이상사", null, null);
      assertThat(toDay.getStudiedOn()).isEqualTo(LocalDate.now());
    }
  }

  @Nested
  @DisplayName("카테고리별 전용 필드")
  class CategoryFields {

    @ParameterizedTest
    @NullAndEmptySource
    @ValueSource(strings = {"   "})
    @DisplayName("강의인데 강사이름이 비어 있으면 '강사 미정'할당")
    void 강사_미정_할당(String instructorName) {
      //given
      LearningActivity activityNoInstructor = new LearningActivity("제목", 30, null,
          Visibility.PUBLIC, ActivityCategory.LECTURE,
          instructorName, null, null);

      // when & then
      assertThat(activityNoInstructor.getInstructorName()).isEqualTo("강사 미정");

    }

    @ParameterizedTest
    @CsvSource({
        "-5, 0", "0, 0", "50, 50", "100, 100", "150, 100"
    })
    @DisplayName("실습 완료율은 0~100으로 보정된다.")
    void 왼료율_보정(int input, int expected) {

      LearningActivity activityPractice = new LearningActivity("제목", 30, null, Visibility.PUBLIC,
          ActivityCategory.PRACTICE, null, input, null);

      assertThat(activityPractice.getCompletionRate()).isEqualTo(expected);
    }

    @Test
    @DisplayName("독서에서 책 제목 필드가 비어있으면 '책 미정' 할당")
    void 책_미정() {

      LearningActivity activityReading = new LearningActivity("제목", 30, null, Visibility.PUBLIC,
          ActivityCategory.READING, null, null, " ");
      assertThat(activityReading.getBookTitle()).isEqualTo("책 미정");
    }

    @Test
    @DisplayName("다른 카테고리의 전용 필드는 값이 들어와도 null로 버려지다.")
    void 다른_카테고리의_필드는_Null로_변환() {

      LearningActivity activityAllCategory = new LearningActivity(
          "제목", 30, null,
          Visibility.PUBLIC,
          ActivityCategory.LECTURE,
          "이강사", 80, "책 제목");

      assertAll(
          () -> assertThat(activityAllCategory.getCompletionRate()).isNull(),
          () -> assertThat(activityAllCategory.getBookTitle()).isNull(),
          () -> assertThat(activityAllCategory.getInstructorName()).isEqualTo("이강사")
      );
    }
    }

  @Nested
  @DisplayName("제목, 시간, 공개여부 변경")
  class Change {

    @Test
    @DisplayName("제목을 바꾸면 변경되고 앞뒤 공백은 제거된다.")
    void 제목_변경() {
      activity.changeTitle(" 새 제목 ");
      assertThat(activity.getTitle()).isEqualTo("새 제목");
    }

    @Test
    @DisplayName("빈 제목으로 바꾸면 예외이고 기존 제목은 유지 된다.")
    void 빈_제목으로_변경_예외() {

      assertThatThrownBy(
          () -> activity.changeTitle(" ")
      ).isInstanceOf(InvalidActivityException.class);
      assertThat(activity.getTitle()).isEqualTo("스프링 강의");
    }

    @ParameterizedTest
    @ValueSource(ints = {0,-5})
    @DisplayName("학습 시간 증가를 0분 이하로 늘리면 예외이고 시간은 그대로이다.")
    void 시간_증가_예외(int minutes) {

      assertThatThrownBy(
          () -> activity.increaseMinutes(minutes)
      ).isInstanceOf(InvalidActivityException.class)
          .hasMessageContaining("1분");
      assertThat(activity.getMinutes()).isEqualTo(30);
    }

    @Test
    @DisplayName("공개와 비공개를 전환할 수 있다.")
    void 공개_비공개_전환() {

      activity.changeToPrivate();
      assertThat(activity.getVisibility()).isEqualTo(Visibility.PRIVATE);

      activity.changeToPublic();
      assertThat(activity.getVisibility()).isEqualTo(Visibility.PUBLIC);
    }
  }

  @Nested
  @DisplayName("태그")
  class Tags {

    @Test
    @DisplayName("추가하면 공백 제거와 소문자로 정규화 된다")
    void 정규화() {

      activity.addTag(" Spring ");

      assertThat(activity.getTags()).containsExactly("spring");
    }

    @Test
    @DisplayName("대소문자만 달라도 중복 저장되지 않는다.")
    void 중복_무시() {

      activity.addTag("spring");
      activity.addTag("SPRING");
      assertThat(activity.getTags()).hasSize(1);
    }

    @ParameterizedTest
    @NullAndEmptySource
    @ValueSource(strings = {"  "})
    @DisplayName("빈 태그는 예외")
    void 빈_태그는_예외(String tag) {
      assertThatThrownBy(
          () -> activity.addTag(tag)
      ).isInstanceOf(InvalidTagException.class);
    }

    @Test
    @DisplayName("태그는 최대 10개이고, 11번째는 예외")
    void 최대_태그() {

      IntStream.range(0, 10).forEach(i -> activity.addTag("tag" + i));

      assertThatThrownBy(
          () -> activity.addTag("tag11")
      ).isInstanceOf(InvalidTagException.class)
          .hasMessageContaining("10개");
    }

    @Test
    @DisplayName("10개가 찬 상태에서도 이미 있는 태그를 다시 넣는 건 예외가 아니다.")
    void 가득_찬_상태에서_중복은_허용() {
      IntStream.range(0, 10).forEach(i -> activity.addTag("tag" + i));

      activity.addTag("TAG1");
      assertThat(activity.getTags()).hasSize(10);
    }

    @Test
    @DisplayName("태그 길이는 20자까지, 21자는 예외")
    void 길이_경계값() {
      activity.addTag("a".repeat(20));
      assertThat(activity.getTags()).hasSize(1);

      assertThatThrownBy(() -> activity.addTag("a".repeat(21)))
          .isInstanceOf(InvalidTagException.class)
          .hasMessageContaining("20자");
    }

    @ParameterizedTest
    @ValueSource(strings = {"spring!", "a b", "java$"})
    @DisplayName("허용되지 않은 문자는 예외")
    void 허용_문자_외_예외(String tag) {
      assertThatThrownBy(() -> activity.addTag(tag))
          .isInstanceOf(InvalidTagException.class)
          .hasMessageContaining("한글");
    }

    @ParameterizedTest
    @ValueSource(strings = {"스프링", "spring-boot", "@java", "#tag", "a1"})
    @DisplayName("한글, 영문, 숫자, @, #, - 는 허용된다")
    void 허용_문자(String tag) {
      activity.addTag(tag);
      assertThat(activity.hasTag(tag)).isTrue();
    }

    @Test
    @DisplayName("태그를 삭제하면 true, 없는 태그를 지우면 false이고 예외는 없다")
    void 삭제() {
      activity.addTag("java");

      assertThat(activity.removeTag("JAVA")).isTrue();
      assertThat(activity.removeTag("java")).isFalse();
      assertThat(activity.getTags()).isEmpty();
    }

    @Test
    @DisplayName("getTags()로 받은 컬렉션은 수정할 수 없다")
    void 읽기_전용() {
      assertThatThrownBy(() -> activity.getTags().add("hack"))
          .isInstanceOf(UnsupportedOperationException.class);
    }
  }


  @Nested
  @DisplayName("소유자")
  class Owner {

    private User userWithId(Long id) {
      User user = new User("닉네임", "a@a.com", "password1234");
      ReflectionTestUtils.setField(user, "id", id);
      return user;
    }

    @Test
    @DisplayName("소유자를 지정하면 isOwnedBy가 그 사용자 id에만 true")
    void 소유자_판단() {
      activity.assignOwner(userWithId(1L));

      assertAll(
          () -> assertThat(activity.isOwnedBy(1L)).isTrue(),
          () -> assertThat(activity.isOwnedBy(2L)).isFalse(),
          () ->  assertThat(activity.isOwnedBy(null)).isFalse()
      );
    }

    @Test
    @DisplayName("소유자가 없는 활동은 누구의 것도 아니다")
    void 소유자_없음() {
      assertThat(activity.isOwnedBy(1L)).isFalse();
    }

    @Test
    @DisplayName("null 소유자를 지정하면 예외")
    void null_소유자_예외() {
      assertThatThrownBy(() -> activity.assignOwner(null))
          .isInstanceOf(InvalidActivityException.class);
    }

  }

}