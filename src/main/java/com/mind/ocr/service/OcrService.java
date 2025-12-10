package com.mind.ocr.service;

import java.io.BufferedInputStream;
import java.io.File;
import java.io.FileInputStream;
import java.io.FileNotFoundException;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.io.PrintWriter;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.List;

import javax.annotation.Resource;

import org.apache.commons.io.FileUtils;
import org.apache.commons.io.IOUtils;
import org.apache.commons.text.StringEscapeUtils;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

import com.itextpdf.text.pdf.PdfReader;
import com.itextpdf.text.pdf.parser.PdfTextExtractor;
import com.mind.ocr.splitOCR.Ocrque;
import com.mind.ocr.splitOCR.Query;

import net.sourceforge.tess4j.Tesseract1;

@Service
public class OcrService {

	@Value("${dms.solr.tika.fileLocation}")
	private String tikaLocation;

	@Value("${dms.searchable.file.path}")
	private String searchableFilePath;

	@Value("${application.server.download.folder}")
	private String tempFdrPath;
	
	
	private static final String FileSeperated="file.separator";

	@Resource
	Query query;

	Tesseract1 instance = null;

	private static final Logger LOGGER = LoggerFactory.getLogger(OcrService.class);

	public boolean doOCR() {
		List<Ocrque> ocrQList = query.getList();
		for (Ocrque ocrque : ocrQList) {
			doOCRForCompletFile(ocrque.getDocId(), ocrque.getDocRevId(), ocrque.getPath(), instance, ocrque);
			query.updateOCRQueueExportStatus(ocrque.getDocId(), 1);
		}
		return true;
	}

	void doOCRForCompletFile(long docId, long docRevId, String path, net.sourceforge.tess4j.Tesseract1 instance,
			Ocrque ocrque) {

		// Create folder for ocr in file server
		path = path.replace("\\", System.getProperty(FileSeperated));
		path = path.replace("//", System.getProperty(FileSeperated));

		// Create temp folder
		String tempFlder = createTempLoc(tempFdrPath);
		// create ocr folder in side temp folder to keep ocr files
		String strOCRFolder = tempFlder + System.getProperty(FileSeperated) + "ocr";

		File createFolderOcr = new File(strOCRFolder);
		if (!createFolderOcr.exists()) {
			createFolderOcr.mkdir();
		}

		String fileTyp = query.getFileType(docId);

		File tikkaLocation = new File(tikaLocation);
		if (!tikkaLocation.exists()) {
			tikkaLocation.mkdirs();
		}
		// main text file for solr tikka
		File orgFile = new File(tempFlder + System.getProperty(FileSeperated) + docId + ".txt");
		OutputStream outputMain = null;
		try {
			outputMain = new FileOutputStream(orgFile, false);
		} catch (FileNotFoundException e1) {
			LOGGER.error("Error SplitOCR -> method:doOCRForPageSplit() ", e1);
		}

		PrintWriter printWriter = null;
		File srcFile = new File(path);
		File desFile = new File(tempFlder + System.getProperty(FileSeperated) + docId + "." + fileTyp);

		copyFilesToTempFolder(srcFile, desFile);

		String fileName = desFile.getAbsolutePath();

		String outFldr = fileName.substring(0, fileName.lastIndexOf(System.getProperty(FileSeperated)));
		String ocrData = null;

		String searchableFile = fileName.substring(0, fileName.lastIndexOf(".")) + "_ocr.pdf";
		ocrData = ocrPDF(fileName);

		try {
			try {
//						if (ocrData.length() < 4) {
				try {

					String mainCommand = "ocrmypdf --tesseract-pagesegmode 1  --optimize 0 --output-type pdf -r --rotate-pages-threshold 50 --fast-web-view 0 --force-ocr -l eng "
							+ fileName + " " + searchableFile;
					LOGGER.info("mainCommand : " + mainCommand);
					Process process = Runtime.getRuntime().exec(mainCommand);
					LOGGER.info("after process:" + process);
					process.waitFor();
					int exitValue = process.exitValue();
					if (exitValue == 0) {
						LOGGER.info("Command executed successfully.");
					} else {
						LOGGER.info("Error executing command. Exit code: " + exitValue);
					}
					File file = new File(searchableFile);
					if (file.exists()) {
						LOGGER.info("File Present in the given folder---" + file);
					}

				} catch (Exception e) {
					e.printStackTrace();
					LOGGER.error("Split File -->IOException:" + e.getMessage());
				}

				ocrData = ocrPDF(searchableFile);

				// }

			} catch (Exception e1) {
				e1.printStackTrace();
			}

			desFile.delete();

			// Rename and Replace Page wise data.

			Path searchableSource = Paths.get(searchableFile);
			Path targetFile = Paths.get(searchableFilePath + System.getProperty(FileSeperated) + docId);

			copyFilesToTempFolder(searchableSource.toFile(), targetFile.toFile());

			File ocrTxtFile = new File(strOCRFolder + System.getProperty(FileSeperated) + docId + ".txt");

			printWriter = new PrintWriter(new FileOutputStream(ocrTxtFile, false));

			printWriter.write(StringEscapeUtils.escapeXml10(ocrData));

			printWriter.close();

			BufferedInputStream input = new BufferedInputStream(new FileInputStream(ocrTxtFile));
			try {
				IOUtils.copy(input, outputMain);
			} catch (IOException e) {
				LOGGER.error("Error SplitOCR -> method:doOCRForPageSplit() " + e);
			}
			IOUtils.closeQuietly(input);
			ocrTxtFile.delete();

		} catch (FileNotFoundException e) {
			LOGGER.error("Error SplitOCR -> method:doOCRForPageSplit() ", e);
			e.printStackTrace();
		}

		IOUtils.closeQuietly(outputMain);
		// move file to tikka location
		LOGGER.info("OCR File Path::" + tikkaLocation + System.getProperty(FileSeperated) + docId + ".txt");
		orgFile.renameTo(new File(tikkaLocation + System.getProperty(FileSeperated) + docId + ".txt"));
		// delete temp folder
		try {
			FileUtils.deleteDirectory(new File(tempFlder));
		} catch (IOException e) {
			LOGGER.error("Error  SplitOCR -> method:doOCRForPageSplit() " + e);
		} // End for look

	}

	String createTempLoc(String TEMP_LOCATION) {
		String filePath = null;
		long currentTime = System.currentTimeMillis();
		File createTempLocation = new File(TEMP_LOCATION + System.getProperty(FileSeperated) + currentTime);
		boolean isDirectoryCreated = createTempLocation.mkdir();
		if (isDirectoryCreated) {
			filePath = createTempLocation.getAbsolutePath();
		}
		return filePath;
	}

	private void copyFilesToTempFolder(File srcFile, File desFile) {
		try(InputStream inputStreamSourceFile=new FileInputStream(srcFile)) {
			OutputStream outputStreamDestinationFile = null;
			outputStreamDestinationFile = new FileOutputStream(desFile);
			writeFileToDisk(inputStreamSourceFile, outputStreamDestinationFile);
		} catch (FileNotFoundException e) {
			LOGGER.error("FileNotFoundException method:copyFilesToTempFolder() "+ e);
		} catch (IOException e) {
			LOGGER.error("Error SplitOCR -> method:copyFilesToTempFolder() "+ e);
		}
	}
	
	private static void writeFileToDisk(InputStream is, OutputStream os) throws IOException {
		byte[] buf = new byte[1024];
		int numRead = 0;
		// read and write operation
		while ((numRead = is.read(buf)) >= 0) {
			os.write(buf, 0, numRead);
		}
		os.close();
		is.close();
	}
	
	public static String ocrPDF(String searchableFile) {
		String fileText = "";
		try {
			// Create PdfReader instance.
			PdfReader pdfReader = new PdfReader(searchableFile);

			int pages = pdfReader.getNumberOfPages();

			// Iterate the pdf through pages.
			for (int i = 1; i <= pages; i++) {
				// Extract the page content using PdfTextExtractor.
				fileText = fileText + PdfTextExtractor.getTextFromPage(pdfReader, i) + " ";
				fileText = StringEscapeUtils.escapeXml10(fileText);
			}
			pdfReader.close();
		} catch (Exception ex) {
			LOGGER.error(ex.getMessage());
		}
		return fileText;
	}

}
