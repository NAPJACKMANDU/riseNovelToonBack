package com.domain.risenoveltoonback.repository.mapper;

import java.util.List;
import java.util.Optional;

import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

import com.domain.risenoveltoonback.model.joinLogin.InformationChangeDto;
import com.domain.risenoveltoonback.model.toonNovel.ToonNovelCommentDto;
import com.domain.risenoveltoonback.model.toonNovel.ToonNovelDto;
import com.domain.risenoveltoonback.model.toonNovel.ToonNovelEpisodeDto;

@Mapper
public interface ToonNovelDataMapper {

    int existsContent(@Param("userId") String userId, @Param("contentId") Long contentId);
    void updateView(@Param("userId") String userId, @Param("contentId") Long contentId);
    void upCountView(Long contentId);
    Optional<ToonNovelDto> findAllToonNovel(Long contentId);
    void setLoveState(@Param("userId") String userId, @Param("contentId") Long contentId);
    void deleteLoveState(@Param("userId") String userId, @Param("contentId") Long contentId);
    List<ToonNovelEpisodeDto> novelToonEpisodesData(@Param("contentId") int contentId, @Param("userId") String userId);
    List <ToonNovelDto> loveContents(String userId);
    Boolean fetchEpisodes(@Param("contentId") int contentId, @Param("userId") String userId);
    int commentHandler(ToonNovelCommentDto toonNovelCommentDto);
    List<ToonNovelCommentDto> commentList(int contentId);
    int commentCount(int contentId);
    void deleteComment(@Param("commentId") int commentId);
    void updateNickName(InformationChangeDto informationChangeDto);
}
