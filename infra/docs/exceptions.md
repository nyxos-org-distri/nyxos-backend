# Terraform Exceptions Log

## EXC-001: Bootstrap S3 State Bucket Configuration via AWS CLI
- **Date:** 2026-11-27
- **Environment:** QA (AWS Academy Learner Lab - Account 496534461995)
- **Reason:** AWS Academy Service Control Policy explicitly denies `s3:GetBucketObjectLockConfiguration`, causing Terraform AWS provider v5.x to fail when reading `aws_s3_bucket` state.
- **Mitigation:** Bucket versioning, AES256 encryption verification, and public access block for `nyxos-qa-tfstate-496534461995` were finalized via `aws s3api` during bootstrap. All application infrastructure in `envs/qa` remains 100% managed by Terraform using this remote S3 backend.
