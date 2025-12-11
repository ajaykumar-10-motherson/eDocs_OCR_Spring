package com.mind.ocr.controller;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

import javax.annotation.Resource;

import com.mind.ocr.service.FileMoveService;
import com.mind.ocr.service.OcrService;
import com.mind.ocr.service.SchedulerService;

import java.util.concurrent.atomic.AtomicBoolean;

@Component
public class SchedulerController {

    @Resource
    private SchedulerService schedulerService;

    @Resource
    private FileMoveService fileMoveService;
    
    @Resource
    private OcrService ocrService;

    private static final Logger LOGGER = LoggerFactory.getLogger(SchedulerController.class);

    /** Enables/disables scheduler (configurable through properties later). */
    private static final boolean ENABLE = true;

    /** Protects from parallel execution. */
    private final AtomicBoolean isRunning = new AtomicBoolean(false);

    @Scheduled(cron = "${scheduler.cron.ocr}")
    public void doOcr() {
        if (!ENABLE) return;

        if (!isRunning.compareAndSet(false, true)) {
            LOGGER.warn("doOcr() skipped — previous execution still running");
            return;
        }

        LOGGER.info("Start OCR Scheduler");

        try {
        	ocrService.doOCR();
        } catch (Exception ex) {
            LOGGER.error("Error occurred in doOcr()", ex);
        } finally {
            isRunning.set(false);
            LOGGER.info("End OCR Scheduler");
        }
    }

    @Scheduled(cron = "${scheduler.cron.fileReplace}")
    public void searchableFilesReplace() {
        if (!ENABLE) return;

        if (!isRunning.compareAndSet(false, true)) {
            LOGGER.warn("searchableFilesReplace skipped — previous task still running");
            return;
        }

        try {
            fileMoveService.fileReplaceProcess();
        } catch (Exception ex) {
            LOGGER.error("Error in searchableFilesReplace()", ex);
        } finally {
            isRunning.set(false);
        }
    }

    @Scheduled(cron = "${scheduler.cron.insertS3Queue}")
    public void insertInS3Queue() {
        if (!ENABLE) return;

        if (!isRunning.compareAndSet(false, true)) {
            LOGGER.warn("insertInS3Queue skipped — previous task still running");
            return;
        }

        try {
            fileMoveService.insertInS3Queue();
        } catch (Exception ex) {
            LOGGER.error("Error in insertInS3Queue()", ex);
        } finally {
            isRunning.set(false);
        }
    }
}