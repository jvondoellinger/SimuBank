package com.jvond.simubank.apis.users.features.processdeletions;
public record ProcessDeletionsResult(int scanned, int deleted, int skipped, int failed, boolean batchLimitReached) { }
