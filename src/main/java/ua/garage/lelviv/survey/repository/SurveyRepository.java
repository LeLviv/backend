package ua.garage.lelviv.survey.repository;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import ua.garage.lelviv.survey.model.Survey;

public interface SurveyRepository extends JpaRepository<Survey, Long> {
    @Query("SELECT s FROM Survey s WHERE s.id IN (SELECT v.surveyId FROM Vote v WHERE v.userId = :userId)")
    Page<Survey> findVotedByUserId(@Param("userId") Long userId, Pageable pageable);
}
