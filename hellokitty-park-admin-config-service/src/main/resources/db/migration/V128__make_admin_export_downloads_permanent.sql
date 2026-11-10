-- Keep completed admin download-center files available long term.
-- This backfill is limited to task IDs whose static file URLs were checked and returned HTTP 200.
UPDATE admin_export_center_task
   SET expires_at = NULL,
       updated_at = CURRENT_TIMESTAMP,
       updated_by = 'system',
       version = version + 1
 WHERE deleted = FALSE
   AND biz_domain <> 'order'
   AND status = 'finished'
   AND expires_at IS NOT NULL
   AND file_path LIKE '/opt/hellokitty-park/static/ng/exports/%'
   AND download_url IS NOT NULL
   AND task_id IN (
       'EXP-20260705160332-496DCEEB',
       'EXP-20260705165645-82000F8C',
       'EXP-20260705165807-A098995E',
       'EXP-20260707140823-38F8EB06',
       'EXP-20260818170232-DBB1F00A',
       'EXP-20260819135744-A7902080',
       'EXP-20260909152949-3394DA5E',
       'EXP-20260911140434-7D1857B3',
       'EXP-20260911142302-28E992B0'
   );

UPDATE admin_marketing_coupon_export_task
   SET expires_at = NULL,
       updated_at = CURRENT_TIMESTAMP,
       updated_by = 'system',
       version = version + 1
 WHERE deleted = FALSE
   AND status = 'finished'
   AND expires_at IS NOT NULL
   AND file_path LIKE '/opt/hellokitty-park/static/ng/exports/%'
   AND download_url IS NOT NULL
   AND task_id IN (
       'MKT-CPN-20260807155727-5EFD1694',
       'MKT-CPN-20260807163557-B5EDAAC6',
       'MKT-CPN-20260807163638-AFECE39F',
       'MKT-CPN-20260807164009-8A5955A3',
       'MKT-CPN-20260807164023-DFDB61A1',
       'MKT-CPN-20260807164241-F381D482',
       'MKT-CPN-20260807164253-AEC5D3FE',
       'MKT-CPN-20260807164336-0BE7AF64',
       'MKT-CPN-20260807165332-5524D640',
       'MKT-CPN-20260807165834-0930E051',
       'MKT-CPN-20260810140302-1DD1D298'
   );
