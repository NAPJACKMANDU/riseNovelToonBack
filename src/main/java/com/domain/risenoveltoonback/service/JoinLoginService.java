package com.domain.risenoveltoonback.service;

import java.io.IOException;
import java.util.List;
import java.util.Map;

import org.springframework.http.ResponseEntity;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.authentication.BadCredentialsException;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;

import com.cloudinary.Cloudinary;
import com.cloudinary.utils.ObjectUtils;
import com.domain.risenoveltoonback.common.constants.ErrorCode;
import com.domain.risenoveltoonback.common.constants.SuccessCode;
import com.domain.risenoveltoonback.entity.RefreshTokenEntity;
import com.domain.risenoveltoonback.exception.CustomException;
import com.domain.risenoveltoonback.jwt.JwtToken;
import com.domain.risenoveltoonback.jwt.JwtTokenProvider;
import com.domain.risenoveltoonback.model.ApiResponse;
import com.domain.risenoveltoonback.model.joinLogin.DuplicateCheckDto;
import com.domain.risenoveltoonback.model.joinLogin.InformationChangeDto;
import com.domain.risenoveltoonback.model.joinLogin.JoinFormDto;
import com.domain.risenoveltoonback.model.joinLogin.LoginFormDto;
import com.domain.risenoveltoonback.model.joinLogin.MyPageDataDto;
import com.domain.risenoveltoonback.model.joinLogin.UserInfoDto;
import com.domain.risenoveltoonback.repository.JoinLoginRepository;
import com.domain.risenoveltoonback.repository.RefreshTokenRepository;
import com.domain.risenoveltoonback.repository.mapper.JoinLoginMapper;
import com.domain.risenoveltoonback.repository.mapper.ToonNovelDataMapper;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;

import org.springframework.security.core.Authentication;
import org.springframework.security.core.userdetails.User;

@Service
@RequiredArgsConstructor
@Slf4j
public class JoinLoginService {

    private final JoinLoginMapper joinLoginMapper;
    private final JoinLoginRepository joinLoginRepository;
    private final PasswordEncoder passwordEncoder;
    private final AuthenticationManager authenticationManager;
    private final JwtTokenProvider jwtTokenProvider;
    private final RefreshTokenRepository refreshTokenRepository;
    private final Cloudinary cloudinary;
    private final ToonNovelDataMapper toonNovelDataMapper;

    // 회원가입
    // TODO : 본인 인증, 카카오로 회원가입, 애플로 회원가입
    public ResponseEntity<ApiResponse<Void>> join(JoinFormDto signUpForm) {

        // 아이디 중복 체크
        if(joinLoginRepository.findByUserId(signUpForm.getUserId()).isPresent()) {
            throw new CustomException(ErrorCode.DUPLICATE_CHECK);
        }

        String encodedPassword = passwordEncoder.encode(signUpForm.getPassword());
        signUpForm.setPassword(encodedPassword);

        joinLoginMapper.joinUser(signUpForm);

        return ResponseEntity.ok(ApiResponse.success(SuccessCode.SUCCESS_JOIN_UP));
    }

        // 아이디, 닉네임 중복 여부
        public ResponseEntity<ApiResponse<Void>> duplicateCheck(DuplicateCheckDto param) {
            
        if (joinLoginMapper.duplicateCheck(param) == 0) {
            if ("userId".equals(param.getTitle())) {
                return ResponseEntity.ok(ApiResponse.success(SuccessCode.SUCCESS_CHECK_ID));
            } else {
                return ResponseEntity.ok(ApiResponse.success(SuccessCode.SUCCESS_CHECK_NICKNAME));
            }
        } else {
            if ("userId".equals(param.getTitle())) {
                throw new CustomException(ErrorCode.DUPLICATE_ID);
            } else {
                throw new CustomException(ErrorCode.DUPLICATE_NICKNAME);
            }
        }
    } 

    // 로그인
    public ResponseEntity<ApiResponse<UserInfoDto>> login(LoginFormDto loginForm) {
        try {
            // 1. 인증 시도
            Authentication authentication = authenticationManager.authenticate(
                    new UsernamePasswordAuthenticationToken(loginForm.getUserId(), loginForm.getPassword())
            );

            // 2. JWT 토큰 생성 및 RefreshToken 저장
            JwtToken jwtToken = jwtTokenProvider.createToken(authentication);
            refreshTokenRepository.save(
                    RefreshTokenEntity.builder()
                            .userId(authentication.getName())
                            .refreshToken(jwtToken.getRefreshToken())
                            .build()
            );

            // 3. 사용자 정보 조회
            if (joinLoginMapper.loginUser(loginForm.getUserId()) <= 0) {
                throw new CustomException(ErrorCode.AGAIN_CHECK);
            }

            UserInfoDto userInfoDto = joinLoginMapper.userInfo(loginForm.getUserId());
            userInfoDto.setAccessToken(jwtToken.getAccessToken());
            userInfoDto.setRefreshToken(jwtToken.getRefreshToken());

            return ResponseEntity.ok(ApiResponse.success(userInfoDto));

        } catch (BadCredentialsException e) {
            throw new CustomException(ErrorCode.AGAIN_CHECK);
        }
    }

        // 새로운 토큰 받기
    public ResponseEntity<ApiResponse<JwtToken>> reissue(String refreshToken) {
        // 1. Refresh Token 검증
        if (!jwtTokenProvider.validateToken(refreshToken)) {
           throw new CustomException(ErrorCode.AGAIN_CHECK);
        }
    
        // 2. 토큰에서 User ID 가져오기
        Authentication authentication = jwtTokenProvider.getAuthentication(refreshToken);
    
        // 3. 저장소에서 User ID 를 기반으로 Refresh Token 값 가져옴
        RefreshTokenEntity dbRefreshToken = refreshTokenRepository.findByUserId(authentication.getName())
                .orElseThrow(() -> new RuntimeException("로그아웃 된 사용자입니다."));
    
        // 4. 토큰 일치 여부 검사
        if (!dbRefreshToken.getRefreshToken().equals(refreshToken)) {
            throw new CustomException(ErrorCode.AGAIN_CHECK);
        }
    
        // 5. 새로운 토큰 생성
        JwtToken newJwtToken = jwtTokenProvider.createToken(authentication);
    
        // 6. 저장소 정보 업데이트 (Rotation)
        dbRefreshToken.updateRefreshToken(newJwtToken.getRefreshToken());
    
    return ResponseEntity.ok(ApiResponse.success(newJwtToken));
}

    // 마이페이지 접속 API
    public ResponseEntity<ApiResponse<List<MyPageDataDto>>> myPageData(String userId){
            List<MyPageDataDto> myPageDataDto = joinLoginMapper.myPageData(userId);
        return ResponseEntity.ok(ApiResponse.success(myPageDataDto));
    }

    // CpName, NickName, 프로필 데이터 변경 
    public ResponseEntity<ApiResponse<Void>> informationChange(InformationChangeDto informationChangeDto) {

        DuplicateCheckDto duplicateCheckDto = new DuplicateCheckDto();
        duplicateCheckDto.setTitle("nickname");
        duplicateCheckDto.setCheckData(informationChangeDto.getNickname());
        duplicateCheckDto.setUserId(informationChangeDto.getUserId());

        UserInfoDto userInfoDto = joinLoginMapper.userInfo(informationChangeDto.getUserId());
        if (userInfoDto == null) {
            throw new CustomException(ErrorCode.INFO_ERROR);
        }
        String oldPublicId = userInfoDto.getProfileId();
        String newPublicId = informationChangeDto.getProfileImageId();

        if (informationChangeDto.getNickname() != null
                && !informationChangeDto.getNickname().isBlank()
                && joinLoginMapper.duplicateCheck(duplicateCheckDto) != 0) {
            throw new CustomException(ErrorCode.DUPLICATE_CHECK);
        }

        joinLoginMapper.informationChange(informationChangeDto);
        toonNovelDataMapper.updateNickName(informationChangeDto);

        if (oldPublicId != null && !oldPublicId.isBlank() && !oldPublicId.equals(newPublicId)) {
            deleteProfileImage(oldPublicId);
        }
        
        return ResponseEntity.ok(ApiResponse.success(SuccessCode.SUCCESS_CHANGE_INFORMATION));
    }

    public void deleteProfileImage(String profileImageId){
        if (profileImageId == null || profileImageId.isBlank()) {
            return;
        }

         try {
            Map result = cloudinary.uploader()
                    .destroy(profileImageId, ObjectUtils.asMap("invalidate", true));
            log.info("cloudinary destroy {} -> {}", profileImageId, result.get("result")); // "ok" 또는 "not found"
        } catch (IOException e) {
            // 삭제 실패해도 사용자 요청은 성공 처리하고 로그만 남김
            log.warn("이미지 삭제 실패: {}", profileImageId, e);
        }
    }
}