package com.jvond.simubank.apis.accounts.application.features.processscheduledpayments;

import com.jvond.simubank.shared.commands.Command;
import com.jvond.simubank.shared.jobs.JobQueue;

public record ProcessScheduledPaymentsCommand() implements Command<JobQueue.DrainResult> { }
