package com.mind.ocr.service;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.nio.file.StandardCopyOption;
import java.util.List;

import javax.annotation.Resource;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

import com.mind.ocr.splitOCR.Ocrque;
import com.mind.ocr.splitOCR.Query;

@Service
public class FileMoveService {

	@Value("${dms.searchable.file.path}")
	private String searchableFilePath;
	@Resource
	Query query;

	public boolean fileReplaceProcess() {
		boolean result = false;
		List<Ocrque> ocrQList = query.getListForSearchable();
		for(Ocrque ocrDetail:ocrQList)	{	
		Path searchableSource = Paths.get(searchableFilePath+System.getProperty("file.separator")+ocrDetail.getDocId());
		Path searchableTarget = Paths.get(ocrDetail.getPath());
		try {
			Files.move(searchableSource, searchableTarget, StandardCopyOption.REPLACE_EXISTING);
			query.updateOCRQueueExportStatus(ocrDetail.getDocId(),2);
		} catch (IOException e) {
			e.printStackTrace();
			return result;
		}
		result=true;
		}
		return result;
	}
	
	/**
	 * Long documentId,Long docRevId,String physicalPath,String physicalLocation
	 * @return
	 */
	public boolean insertInS3Queue() {
		List<Ocrque> ocrQList = query.getListS3Insert();
		for(Ocrque ocrDetail:ocrQList){	
			query.insertIntoS3Queue(ocrDetail.getDocId(),ocrDetail.getDocRevId(),ocrDetail.getPath(),ocrDetail.getPath());
		}
		return false;
	}
	

}
