package com.xinrun.system.mapper;

import com.xinrun.system.domain.GcpSubject;

import java.util.List;

public interface GcpSubjectMapper {
    GcpSubject selectGcpSubjectById(Long id);

    List<GcpSubject> selectGcpSubjectList(GcpSubject gcpSubject);

    List<GcpSubject> selectEnabledGcpSubjectOptions();

    int insertGcpSubject(GcpSubject gcpSubject);

    int updateGcpSubject(GcpSubject gcpSubject);

    int deleteGcpSubjectByIds(Long[] ids);
}
