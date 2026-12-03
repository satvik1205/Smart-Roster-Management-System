package com.datastraw.roster.service;

import com.datastraw.roster.domain.PublicHoliday;
import com.datastraw.roster.dto.PublicHolidayDto;
import com.datastraw.roster.dto.PublicHolidayRequest;
import com.datastraw.roster.repository.PublicHolidayRepository;
import com.datastraw.roster.security.AccessGuard;
import com.datastraw.roster.security.AuthPrincipal;
import com.datastraw.roster.web.ApiException;
import lombok.RequiredArgsConstructor;
import org.springframework.cache.annotation.CacheEvict;
import org.springframework.cache.annotation.Cacheable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

@Service
@RequiredArgsConstructor
public class PublicHolidayService {
    private final PublicHolidayRepository holidayRepository;
    private final AccessGuard accessGuard;

    @Transactional(readOnly = true)
    @Cacheable(cacheNames = "holidays", key = "'all'")
    public List<PublicHolidayDto> list(AuthPrincipal current) {
        accessGuard.requireAuthenticated(current);
        return holidayRepository.findAllByOrderByDateAsc().stream()
                .map(PublicHolidayDto::from)
                .toList();
    }

    @Transactional(readOnly = true)
    public PublicHolidayDto get(Long id, AuthPrincipal current) {
        accessGuard.requireAuthenticated(current);
        return PublicHolidayDto.from(find(id));
    }

    @Transactional
    @CacheEvict(cacheNames = "holidays", allEntries = true)
    public PublicHolidayDto create(PublicHolidayRequest request, AuthPrincipal current) {
        accessGuard.requireAdmin(current);
        if (holidayRepository.existsByDate(request.date())) {
            throw ApiException.conflict("PUBLIC_HOLIDAY_EXISTS",
                    "A public holiday already exists on this date");
        }
        PublicHoliday holiday = holidayRepository.save(
                new PublicHoliday(request.name().trim(), request.date()));
        return PublicHolidayDto.from(holiday);
    }

    @Transactional
    @CacheEvict(cacheNames = "holidays", allEntries = true)
    public PublicHolidayDto update(Long id, PublicHolidayRequest request, AuthPrincipal current) {
        accessGuard.requireAdmin(current);
        PublicHoliday holiday = find(id);
        if (holidayRepository.existsByDateAndIdNot(request.date(), id)) {
            throw ApiException.conflict("PUBLIC_HOLIDAY_EXISTS",
                    "A public holiday already exists on this date");
        }
        holiday.setName(request.name().trim());
        holiday.setDate(request.date());
        return PublicHolidayDto.from(holiday);
    }

    @Transactional
    @CacheEvict(cacheNames = "holidays", allEntries = true)
    public void delete(Long id, AuthPrincipal current) {
        accessGuard.requireAdmin(current);
        holidayRepository.delete(find(id));
    }

    private PublicHoliday find(Long id) {
        return holidayRepository.findById(id)
                .orElseThrow(() -> ApiException.notFound("Public holiday not found"));
    }
}
